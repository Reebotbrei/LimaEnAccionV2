package com.limaenaccion.feature_settings.presentation

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.SqliteDatabaseHelper
import com.limaenaccion.core.data.local.dao.ColaEnvioDao
import com.limaenaccion.core.data.local.dao.ContactoDao
import com.limaenaccion.core.data.local.dao.ReporteDao
import com.limaenaccion.core.data.local.dao.UsuarioDao
import java.io.File
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.core.data.network.model.RegisterRequest
import com.limaenaccion.core.data.preferences.model.DoNotDisturbPrefs
import com.limaenaccion.core.data.preferences.PreferencesRepository
import com.limaenaccion.core.data.preferences.PreferencesRepositoryImpl
import com.limaenaccion.core.data.session.SessionManager
import com.limaenaccion.feature_auth.data.repository.UsuarioRepository
import com.limaenaccion.feature_auth.data.repository.UsuarioRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val SUPPORT_ARCO_EMAIL = "soportelimaenaccion@gmail.com"

data class PersonalDataSummary(
    val fullName: String = "",
    val dni: String = "",
    val gender: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val district: String = "",
    val neighborhood: String = "",
    val trustedContacts: List<String> = emptyList(),
    val localReportsCount: Int = 0
)

fun buildArcoAccessEmailSubject(): String =
    "Solicitud de Acceso a Datos Personales (ARCO) - Lima en Acción"

fun buildArcoAccessEmailBody(summary: PersonalDataSummary): String {
    val name = summary.fullName.ifBlank { "No registrado" }
    val dni = summary.dni.ifBlank { "No registrado" }
    val email = summary.email.ifBlank { "No registrado" }
    val phone = summary.phoneNumber.ifBlank { "No registrado" }
    val zone = listOf(summary.neighborhood, summary.district)
        .filter { it.isNotBlank() }
        .joinToString(", ")
        .ifBlank { "No registrado" }

    return buildString {
        appendLine("Estimado equipo de Lima en Acción,")
        appendLine()
        appendLine("En ejercicio de mi Derecho de Acceso previsto en la Ley N° 29733 (Ley de Protección de Datos Personales) y su Reglamento aprobado por D.S. N° 016-2024-JUS, solicito una copia completa de mis datos personales almacenados en la plataforma.")
        appendLine()
        appendLine("Datos del titular:")
        appendLine("- Nombre completo: $name")
        appendLine("- DNI: $dni")
        appendLine("- Correo registrado: $email")
        appendLine("- Celular: $phone")
        appendLine("- Zona registrada: $zone")
        appendLine("- Contactos de confianza en dispositivo: ${summary.trustedContacts.size}")
        appendLine()
        append("Quedo atento(a) a su respuesta dentro de los plazos establecidos por ley.")
    }
}

data class SettingsUiState(
    // Pref #1 - Tema ("Sistema", "Claro", "Oscuro", "Daltonico", "AltoContraste")
    val theme: String = "Sistema",
    // Pref #2 - Idioma ("ES", "EN")
    val language: String = "ES",
    // Pref #3 - Tamaño de fuente (12sp a 30sp)
    val fontSizeSp: Float = 16f,
    // Pref #4 - Omitir pantalla de carga
    val skipLoadingScreen: Boolean = false,
    // Pref #5 - Permiso de ubicación GPS
    val locationPermissionGranted: Boolean = false,
    // Pref #6 - Visibilidad del teléfono ante vecinos
    val phoneVisible: Boolean = true,
    // Pref #7 - Notificaciones push maestras
    val pushNotificationsEnabled: Boolean = true,
    // Pref #8 - Radio de alertas (500m, 1000m, 3000m)
    val alertRadiusMeters: Int = 1000,
    // Pref #9 - Filtro por incidentes
    val incidentTypesFilter: Set<String> = setOf("ROBO", "SOSPECHOSO", "EMERGENCIA_MEDICA", "INCENDIO", "ACCIDENTE", "VANDALISMO"),
    // Pref #10 - Modo No Molestar
    val doNotDisturb: DoNotDisturbPrefs = DoNotDisturbPrefs(),
    // Pref #11 - Notificación de borrado de caché
    val cacheClearedMessage: String? = null,
    // Pref #13 - Anular modo silencioso para SOS
    val overrideSilentModeForSos: Boolean = true,
    // Pref #14 - Nombre del contacto de auxilio principal
    val primaryContactName: String? = null,
    // Pref #15 - URL del Servidor Backend (IP dinámica)
    val serverUrl: String = com.limaenaccion.core.data.network.RetrofitClient.baseUrl,
    val showServerConfig: Boolean = false,
    // Información general
    val registeredZone: String = "Caja de Agua, SJL",
    val appVersion: String = "v${com.limaenaccion.BuildConfig.VERSION_NAME}",
    // Diálogos de confirmación
    val showLogoutDialog: Boolean = false,
    val showDeleteAccountDialog: Boolean = false,
    val showClearCacheDialog: Boolean = false,
    val showTermsSheet: Boolean = false,
    // Derecho de Acceso ARCO
    val showPersonalDataDialog: Boolean = false,
    val personalData: PersonalDataSummary = PersonalDataSummary()
)

class SettingsViewModel @JvmOverloads constructor(
    application: Application,
    private val preferencesRepository: PreferencesRepository = PreferencesRepositoryImpl(application),
    private val contactoDao: ContactoDao = AppDatabase.getInstance(application).contactoDao(),
    private val reporteDao: ReporteDao = AppDatabase.getInstance(application).reporteDao(),
    private val usuarioDao: UsuarioDao = AppDatabase.getInstance(application).usuarioDao(),
    private val colaEnvioDao: ColaEnvioDao = AppDatabase.getInstance(application).colaEnvioDao(),
    private val sqliteHelper: SqliteDatabaseHelper = SqliteDatabaseHelper.getInstance(application),
    private val usuarioRepository: UsuarioRepository = UsuarioRepositoryImpl(usuarioDao = usuarioDao)
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadAllPreferences()
    }

    private fun loadAllPreferences() {
        viewModelScope.launch {
            val theme = preferencesRepository.theme.first()
            val language = preferencesRepository.language.first()
            val fontSize = preferencesRepository.fontSize.first()
            val skipLoading = preferencesRepository.skipLoadingScreen.first()
            val location = preferencesRepository.locationPermissionGranted.first()
            val phoneVisible = preferencesRepository.phoneVisible.first()
            val push = preferencesRepository.notificationsActive.first()
            val radius = preferencesRepository.alertRadiusMeters.first()
            val types = preferencesRepository.incidentTypesFilter.first()
            val dnd = preferencesRepository.doNotDisturb.first()
            val overrideSilent = preferencesRepository.overrideSilentModeForSos.first()
            val savedServerUrl = preferencesRepository.serverBaseUrl.first()

            val primaryContact = withContext(Dispatchers.IO) {
                contactoDao.obtenerContactoPrincipal().first()
            }

            val user = SessionManager.currentUser.value
            val zone = if (user != null) {
                listOf(user.urbanizacion, user.distrito).filter { it.isNotBlank() }.joinToString(", ")
            } else "Caja de Agua, SJL"

            _uiState.value = _uiState.value.copy(
                theme = theme,
                language = language,
                fontSizeSp = fontSize,
                skipLoadingScreen = skipLoading,
                locationPermissionGranted = location,
                phoneVisible = phoneVisible,
                pushNotificationsEnabled = push,
                alertRadiusMeters = radius,
                incidentTypesFilter = types,
                doNotDisturb = dnd,
                overrideSilentModeForSos = overrideSilent,
                serverUrl = savedServerUrl,
                registeredZone = zone.ifBlank { "Lima, Perú" },
                primaryContactName = primaryContact?.let { "${it.nombre} (${it.telefono})" }
            )
        }
    }

    // Pref #1: Tema
    fun onThemeChange(newTheme: String) {
        _uiState.value = _uiState.value.copy(theme = newTheme)
        viewModelScope.launch { preferencesRepository.setTheme(newTheme) }
    }

    // Pref #2: Idioma
    fun onLanguageChange(newLang: String) {
        _uiState.value = _uiState.value.copy(language = newLang)
        viewModelScope.launch { preferencesRepository.setLanguage(newLang) }
    }

    // Pref #3: Tamaño de Fuente
    fun onFontSizeChange(newSizeSp: Float) {
        _uiState.value = _uiState.value.copy(fontSizeSp = newSizeSp)
        viewModelScope.launch { preferencesRepository.setFontSize(newSizeSp) }
    }

    // Pref #4: Omitir Pantalla de Carga
    fun onToggleSkipLoadingScreen(skip: Boolean) {
        _uiState.value = _uiState.value.copy(skipLoadingScreen = skip)
        viewModelScope.launch { preferencesRepository.setSkipLoadingScreen(skip) }
    }

    // Pref #6: Visibilidad del Teléfono
    fun onTogglePhoneVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(phoneVisible = visible)
        viewModelScope.launch { preferencesRepository.setPhoneVisible(visible) }
    }

    // Pref #7: Notificaciones Push
    fun onTogglePushNotifications(active: Boolean) {
        _uiState.value = _uiState.value.copy(pushNotificationsEnabled = active)
        viewModelScope.launch { preferencesRepository.setNotificationsActive(active) }
    }

    // Pref #8: Radio de Alertas
    fun onAlertRadiusChange(radiusMeters: Int) {
        _uiState.value = _uiState.value.copy(alertRadiusMeters = radiusMeters)
        viewModelScope.launch { preferencesRepository.setAlertRadiusMeters(radiusMeters) }
    }

    // Pref #9: Filtro por Incidente
    fun onToggleIncidentType(type: String) {
        val currentSet = _uiState.value.incidentTypesFilter.toMutableSet()
        if (currentSet.contains(type)) {
            if (currentSet.size > 1) currentSet.remove(type) // Mantener al menos 1
        } else {
            currentSet.add(type)
        }
        _uiState.value = _uiState.value.copy(incidentTypesFilter = currentSet)
        viewModelScope.launch { preferencesRepository.setIncidentTypesFilter(currentSet) }
    }

    // Pref #10: Modo No Molestar
    fun onToggleDoNotDisturb(enabled: Boolean) {
        val updated = _uiState.value.doNotDisturb.copy(enabled = enabled)
        _uiState.value = _uiState.value.copy(doNotDisturb = updated)
        viewModelScope.launch { preferencesRepository.setDoNotDisturb(updated) }
    }

    fun onDoNotDisturbHoursChange(startHour: Int, endHour: Int) {
        val updated = _uiState.value.doNotDisturb.copy(startHour = startHour, endHour = endHour)
        _uiState.value = _uiState.value.copy(doNotDisturb = updated)
        viewModelScope.launch { preferencesRepository.setDoNotDisturb(updated) }
    }

    // Pref #11: Borrado de Caché
    fun onShowClearCacheDialog() { _uiState.value = _uiState.value.copy(showClearCacheDialog = true) }
    fun onDismissClearCacheDialog() { _uiState.value = _uiState.value.copy(showClearCacheDialog = false) }

    fun onConfirmClearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Limpiar tabla Room de caché de usuario
                usuarioDao.limpiarSesion()
                // 2. Limpiar reportes temporales en Room
                reporteDao.eliminarTodos()
                // 3. Limpiar directorio de caché del sistema Android
                getApplication<Application>().cacheDir.deleteRecursively()
                getApplication<Application>().externalCacheDir?.deleteRecursively()
                getApplication<Application>().codeCacheDir.deleteRecursively()

                Log.d("SETTINGS", "✅ Caché purgada completamente (usuario_cache, reportes y disco)")

                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        showClearCacheDialog = false,
                        cacheClearedMessage = "Caché de Room (usuario_cache), reportes y disco liberada correctamente."
                    )
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        showClearCacheDialog = false,
                        cacheClearedMessage = "Error al limpiar caché: ${e.message}"
                    )
                }
            }
        }
    }

    fun onDismissCacheMessage() {
        _uiState.value = _uiState.value.copy(cacheClearedMessage = null)
    }

    // Pref #13: Anular Modo Silencioso para SOS
    fun onToggleOverrideSilentMode(override: Boolean) {
        _uiState.value = _uiState.value.copy(overrideSilentModeForSos = override)
        viewModelScope.launch { preferencesRepository.setOverrideSilentModeForSos(override) }
    }

    // Configuración Servidor Backend (IP dinámica)
    fun onShowServerConfig() {
        _uiState.value = _uiState.value.copy(showServerConfig = true)
    }

    fun onDismissServerConfig() {
        _uiState.value = _uiState.value.copy(showServerConfig = false)
    }

    fun onServerUrlChanged(newUrl: String) {
        viewModelScope.launch {
            preferencesRepository.setServerBaseUrl(newUrl)
            com.limaenaccion.core.data.network.RetrofitClient.setBaseUrl(newUrl)
            _uiState.value = _uiState.value.copy(serverUrl = newUrl, showServerConfig = false)
        }
    }

    // Sesión
    fun onLogoutClicked() { _uiState.value = _uiState.value.copy(showLogoutDialog = true) }
    fun onDismissLogoutDialog() { _uiState.value = _uiState.value.copy(showLogoutDialog = false) }

    // Pref #16: Eliminación de Cuenta (Ley N° 29733)
    fun onDeleteAccountClicked() { _uiState.value = _uiState.value.copy(showDeleteAccountDialog = true) }
    fun onDismissDeleteAccountDialog() { _uiState.value = _uiState.value.copy(showDeleteAccountDialog = false) }

    fun onConfirmDeleteAccount(onAccountDeleted: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentUser = SessionManager.currentUser.value
            val email = currentUser?.correo.orEmpty()
            val dni = currentUser?.dni.orEmpty()

            Log.d("SETTINGS", "🗑️ Iniciando eliminación total de cuenta para: $email (DNI: $dni)")

            // 1. Eliminar en API Service Node.js (REST)
            try {
                RetrofitClient.instance.deleteAccount(
                    RegisterRequest(
                        email = email,
                        correo = email,
                        dni = dni
                    )
                )
                Log.d("SETTINGS", "✅ Cuenta eliminada de Node.js API Service")
            } catch (e: Exception) {
                Log.w("SETTINGS", "Aviso API Service delete: ${e.message}")
            }

            // 2. Eliminar en Firebase Firestore (Nube de Google)
            try {
                usuarioRepository.eliminarCuenta(email, dni)
                Log.d("SETTINGS", "✅ Cuenta eliminada de Firebase Firestore")
            } catch (e: Exception) {
                Log.w("SETTINGS", "Aviso Firebase delete: ${e.message}")
            }

            // 3. Eliminar en SQLite local (Room + SQLiteOpenHelper)
            try {
                if (email.isNotBlank()) {
                    usuarioDao.eliminarPorCorreo(email)
                    sqliteHelper.eliminarUsuario(email)
                }
                usuarioDao.limpiarSesion()
                reporteDao.eliminarTodos()
                contactoDao.eliminarTodos()
                colaEnvioDao.eliminarTodos()
                File(getApplication<Application>().filesDir, "pending_report_photos").deleteRecursively()
                Log.d("SETTINGS", "✅ Cuenta y datos eliminados de SQLite local")
            } catch (e: Exception) {
                Log.e("SETTINGS", "Error al eliminar en SQLite: ${e.message}")
            }

            // 4. Purgar preferencias, sesión activa y caché del teléfono
            preferencesRepository.clearSession()
            preferencesRepository.clearAllPreferences()
            SessionManager.clearSession()
            getApplication<Application>().cacheDir.deleteRecursively()
            getApplication<Application>().externalCacheDir?.deleteRecursively()

            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(showDeleteAccountDialog = false)
                onAccountDeleted()
            }
        }
    }

    fun onShowTermsClicked() {
        _uiState.value = _uiState.value.copy(showTermsSheet = true)
    }

    fun onDismissTermsSheet() {
        _uiState.value = _uiState.value.copy(showTermsSheet = false)
    }

    // Derecho de Acceso ARCO ("Mis datos personales")
    fun onShowPersonalDataClicked() {
        viewModelScope.launch {
            val user = SessionManager.currentUser.value
            val ownerEmail = user?.correo?.trim()?.lowercase().orEmpty()
            val (contacts, localReportsCount) = withContext(Dispatchers.IO) {
                val list = if (ownerEmail.isBlank()) {
                    contactoDao.obtenerListaTodos()
                } else {
                    contactoDao.obtenerListaDeUsuario(ownerEmail)
                }
                val formatted = list.map { c ->
                    val base = "${c.nombre} (${c.parentesco}) · ${c.telefono}"
                    if (c.correo.isNotBlank()) "$base · ${c.correo}" else base
                }
                val reportsCount = if (ownerEmail.isBlank()) {
                    0
                } else {
                    reporteDao.obtenerListaPorUsuario(ownerEmail).size
                }
                formatted to reportsCount
            }

            _uiState.value = _uiState.value.copy(
                showPersonalDataDialog = true,
                personalData = PersonalDataSummary(
                    fullName = user?.nombreCompleto.orEmpty(),
                    dni = user?.dni.orEmpty(),
                    gender = user?.genero.orEmpty(),
                    email = user?.correo.orEmpty(),
                    phoneNumber = user?.telefono.orEmpty(),
                    district = user?.distrito.orEmpty(),
                    neighborhood = user?.urbanizacion.orEmpty(),
                    trustedContacts = contacts,
                    localReportsCount = localReportsCount
                )
            )
        }
    }

    fun onDismissPersonalDataDialog() {
        _uiState.value = _uiState.value.copy(showPersonalDataDialog = false)
    }
}
