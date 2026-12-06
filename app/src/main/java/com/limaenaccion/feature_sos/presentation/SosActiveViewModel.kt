package com.limaenaccion.feature_sos.presentation

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.dao.ContactoDao
import com.limaenaccion.core.data.local.entities.ContactoEntity
import com.limaenaccion.core.data.network.ApiService
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.core.data.network.model.ContactoDto
import com.limaenaccion.core.data.network.model.CreateReportRequest
import com.limaenaccion.feature_sos.tracking.SosTrackingService
import com.limaenaccion.core.data.preferences.PreferencesRepository
import com.limaenaccion.core.data.preferences.PreferencesRepositoryImpl
import com.limaenaccion.core.data.session.SessionManager
import com.limaenaccion.core.util.DeviceLocationProvider
import com.limaenaccion.feature_sos.domain.model.SosDeliveryState
import com.limaenaccion.feature_sos.domain.model.SosSessionConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class SosActiveUiState(
    val deliveryState: SosDeliveryState = SosDeliveryState.PREPARANDO,
    val primaryContact: ContactoEntity? = null,
    val allContacts: List<ContactoEntity> = emptyList(),
    val contactPhones: List<String> = emptyList(),
    val radiusMeters: Int = 1000,
    val deactivated: Boolean = false,
    val isSilentMode: Boolean = SosSessionConfig.isSilentMode,
    val isDemoMode: Boolean = SosSessionConfig.isDemoMode,
    /** null hasta cargar la preferencia: la alarma no arranca antes para no sonar al máximo por error. */
    val overrideSilentMode: Boolean? = null,
    val latitude: Double = DeviceLocationProvider.DEFAULT_LIMA_LAT,
    val longitude: Double = DeviceLocationProvider.DEFAULT_LIMA_LNG,
    val addressDesc: String = "Detectando ubicación GPS en tiempo real...",
    val smsText: String = "¡ALERTA SOS VECINAL! Me encuentro en peligro y necesito ayuda en mi ubicación.",
    val smsSentNotice: Boolean = false,
    val emailsNotifiedCount: Int = 0,
    val contactsWithEmailCount: Int = 0,
    val emailNotifyAttempted: Boolean = false,
    val emailsPendingCount: Int = 0,
    val emailLimitReached: Boolean = false,
    /** Enlace público de ubicación en vivo (lo reciben los contactos por correo y SMS). */
    val liveTrackingUrl: String? = null,
    val liveTrackingActive: Boolean = false,
    val errorMessage: String? = null
)

class SosActiveViewModel @JvmOverloads constructor(
    application: Application,
    private val contactoDao: ContactoDao = AppDatabase.getInstance(application).contactoDao(),
    private val preferencesRepository: PreferencesRepository = PreferencesRepositoryImpl(application),
    private val apiService: ApiService = RetrofitClient.instance
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SosActiveUiState())
    val uiState: StateFlow<SosActiveUiState> = _uiState.asStateFlow()

    /** ID único por sesión de SOS: se reutiliza en reintentos para no duplicar documentos al reconectar. */
    private val sosId: String = "sos_${System.currentTimeMillis()}"
    private var dispatchJob: Job? = null

    init {
        loadSosConfigAndContacts()
        startDispatchFlow()
    }

    private fun loadSosConfigAndContacts() {
        viewModelScope.launch {
            val radius = try {
                preferencesRepository.alertRadiusMeters.first()
            } catch (_: Exception) {
                1000
            }

            val overrideSilent = try {
                preferencesRepository.overrideSilentModeForSos.first()
            } catch (_: Exception) {
                true
            }
            _uiState.value = _uiState.value.copy(overrideSilentMode = overrideSilent)

            // Observar contactos guardados en Room
            val ownerEmail = SessionManager.currentUser.value?.correo.orEmpty()
            (if (ownerEmail.isBlank()) contactoDao.obtenerTodos() else contactoDao.obtenerDeUsuario(ownerEmail)).collect { contactsList ->
                val primary = contactsList.firstOrNull { it.esPrincipal } ?: contactsList.firstOrNull()
                val phones = contactsList.map { it.telefono }
                val st = _uiState.value
                val text = buildSmsText(st.latitude, st.longitude, st.addressDesc, st.liveTrackingUrl)

                _uiState.value = _uiState.value.copy(
                    primaryContact = primary,
                    allContacts = contactsList,
                    contactPhones = phones,
                    contactsWithEmailCount = contactsList.count { it.correo.isNotBlank() },
                    radiusMeters = radius,
                    smsText = text
                )
            }
        }
    }

    fun startDispatchFlow() {
        dispatchJob?.cancel()
        dispatchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                deliveryState = SosDeliveryState.PREPARANDO,
                emailsNotifiedCount = 0,
                emailsPendingCount = 0,
                emailLimitReached = false,
                emailNotifyAttempted = false,
                errorMessage = null
            )

            // Paso 1: Captura activa del sensor GPS en hardware real
            val loc = DeviceLocationProvider.getBestLocation(getApplication())
            val text = buildSmsText(loc.latitude, loc.longitude, loc.address, _uiState.value.liveTrackingUrl)

            _uiState.value = _uiState.value.copy(
                latitude = loc.latitude,
                longitude = loc.longitude,
                addressDesc = loc.address,
                smsText = text,
                deliveryState = SosDeliveryState.ENVIANDO
            )

            if (_uiState.value.isDemoMode) {
                // Flujo seguro de simulación / modo prueba
                delay(1200)
                _uiState.value = _uiState.value.copy(deliveryState = SosDeliveryState.RECIBIDA_SISTEMA)
            } else {
                com.limaenaccion.core.util.OwnIncidentRegistry.add(sosId)
                val currentUser = SessionManager.currentUser.value
                val userEmail = currentUser?.correo ?: "vecino_sos@limaenaccion.pe"
                val userName = currentUser?.nombreCompleto ?: "Ciudadano en Alerta"
                val contacts = withContext(Dispatchers.IO) { currentUser?.correo.orEmpty().let { if (it.isBlank()) contactoDao.obtenerListaTodos() else contactoDao.obtenerListaDeUsuario(it) } }
                // El teléfono solo se publica en el reporte si el usuario lo permitió en Ajustes
                val phoneVisible = try { preferencesRepository.phoneVisible.first() } catch (_: Exception) { false }
                val contactsDto = contacts.map {
                    ContactoDto(
                        id = it.id.toString(),
                        nombre = it.nombre,
                        telefono = it.telefono,
                        parentesco = it.parentesco,
                        esPrincipal = it.esPrincipal,
                        correo = it.correo
                    )
                }

                // Envío en paralelo a Firestore y Backend con el mismo sosId (reduce espera sin red y evita duplicados)
                val (firestoreOk, backendResult) = coroutineScope {
                    val firestoreDeferred = async(Dispatchers.IO) {
                        try {
                            val firestore = FirebaseFirestore.getInstance()
                            val reportDoc = hashMapOf(
                                "id" to sosId,
                                "usuarioId" to userEmail,
                                "usuarioNombre" to userName,
                                "esAnonimo" to false,
                                "tipo" to "SOS",
                                "titulo" to "ALERTA SOS DE EMERGENCIA",
                                "descripcion" to "Alerta SOS emitida por ciudadano en peligro en ${loc.address}",
                                "latitud" to loc.latitude,
                                "longitud" to loc.longitude,
                                "fotoUrl" to "",
                                "fotoBase64" to "",
                                "creadoEn" to System.currentTimeMillis(),
                                "venceEn" to (System.currentTimeMillis() + 6 * 3600000L),
                                "estado" to "REPORTADO",
                                "esSos" to true,
                                "witnessCount" to 1,
                                "falseReportsCount" to 0,
                                "commentsCount" to 0
                            )
                            val sent = withTimeoutOrNull(5_000L) {
                                firestore.collection("reportes").document(sosId).set(reportDoc).await()
                                true
                            } == true
                            if (sent) {
                                Log.d("SOS_VM", "✅ [FIRESTORE] Alerta SOS transmitida en vivo con GPS real: ${loc.latitude}, ${loc.longitude}")
                            } else {
                                Log.w("SOS_VM", "Timeout Firestore SOS: sin confirmación del servidor en 5s")
                            }
                            sent
                        } catch (e: Exception) {
                            Log.w("SOS_VM", "Aviso Firestore SOS: ${e.message}")
                            false
                        }
                    }

                    val backendDeferred = async(Dispatchers.IO) {
                        try {
                            val resp = apiService.createReport(
                                CreateReportRequest(
                                    id = sosId,
                                    tipo = "SOS",
                                    titulo = "ALERTA SOS DE EMERGENCIA",
                                    descripcion = "Alerta SOS emitida por ciudadano en peligro en ${loc.address}",
                                    latitud = loc.latitude,
                                    longitud = loc.longitude,
                                    esSos = true,
                                    usuarioId = userEmail,
                                    usuarioNombre = userName,
                                    esAnonimo = false,
                                    usuarioTelefono = if (phoneVisible) currentUser?.telefono else null,
                                    telefonoContactoSos = currentUser?.telefono,
                                    contactosSos = contactsDto
                                )
                            )
                            true to resp
                        } catch (e: Exception) {
                            Log.w("SOS_VM", "Aviso backend SOS: ${e.message}")
                            false to null
                        }
                    }

                    firestoreDeferred.await() to backendDeferred.await()
                }
                val (backendOk, resp) = backendResult
                val notif = resp?.notificaciones
                val tracking = resp?.seguimiento?.takeIf { it.token.isNotBlank() && it.url.isNotBlank() }
                val trackingStarted = tracking != null && SosTrackingService.hasLocationPermission(getApplication())
                if (tracking != null && trackingStarted) {
                    // Ubicación en vivo: sigue enviando la posición aunque se apague la pantalla
                    SosTrackingService.start(getApplication(), sosId, tracking.token)
                }
                val sentEmails = notif?.correosEnviados ?: 0
                val withEmailCount = contacts.count { it.correo.isNotBlank() }

                // Estado honesto: la alerta cuenta como registrada si llegó a la red vecinal (Firestore) o al
                // backend; además reportamos cuántos contactos fueron notificados automáticamente por correo.
                _uiState.value = if (firestoreOk || backendOk) {
                    _uiState.value.copy(
                        deliveryState = SosDeliveryState.RECIBIDA_SISTEMA,
                        emailsNotifiedCount = sentEmails,
                        emailsPendingCount = notif?.correosPendientes ?: 0,
                        emailLimitReached = notif?.limiteAlcanzado == true,
                        contactsWithEmailCount = withEmailCount,
                        emailNotifyAttempted = true,
                        liveTrackingUrl = tracking?.url ?: _uiState.value.liveTrackingUrl,
                        liveTrackingActive = trackingStarted || _uiState.value.liveTrackingActive,
                        smsText = buildSmsText(loc.latitude, loc.longitude, loc.address, tracking?.url ?: _uiState.value.liveTrackingUrl)
                    )
                } else {
                    _uiState.value.copy(
                        deliveryState = SosDeliveryState.ERROR_ENVIO,
                        emailsNotifiedCount = 0,
                        contactsWithEmailCount = withEmailCount,
                        emailNotifyAttempted = true,
                        errorMessage = "Sin confirmación del servidor; se enviará al recuperar señal. Llama o envía el SMS ahora."
                    )
                }
            }
        }
    }

    fun retryDispatch() {
        startDispatchFlow()
    }

    fun toggleSilentMode() {
        SosSessionConfig.isSilentMode = !_uiState.value.isSilentMode
        _uiState.value = _uiState.value.copy(isSilentMode = SosSessionConfig.isSilentMode)
    }

    fun toggleDemoMode() {
        SosSessionConfig.isDemoMode = !_uiState.value.isDemoMode
        _uiState.value = _uiState.value.copy(isDemoMode = SosSessionConfig.isDemoMode)
        startDispatchFlow()
    }

    fun onDeactivateClicked() {
        dispatchJob?.cancel()
        // Termina la ubicación en vivo: la página de los contactos muestra "Alerta finalizada"
        if (_uiState.value.liveTrackingActive) SosTrackingService.stop(getApplication())
        SosSessionConfig.reset()
        _uiState.value = _uiState.value.copy(deactivated = true)
    }

    private fun buildSmsText(lat: Double, lng: Double, address: String, liveUrl: String?): String {
        val base = "¡ALERTA SOS VECINAL! Me encuentro en peligro y necesito auxilio inmediato."
        return if (liveUrl != null) {
            "$base Sigue mi ubicación EN VIVO: $liveUrl (punto inicial: https://maps.google.com/?q=$lat,$lng)"
        } else {
            "$base Mi ubicación GPS: https://maps.google.com/?q=$lat,$lng ($address)"
        }
    }

    fun onSmsSent() {
        _uiState.value = _uiState.value.copy(smsSentNotice = true)
    }
}
