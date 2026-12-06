package com.limaenaccion.feature_reports.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.dao.ColaEnvioDao
import com.limaenaccion.core.data.local.dao.ReporteDao
import com.limaenaccion.core.data.local.entities.ReporteEntity
import com.limaenaccion.core.data.network.ApiService
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.core.data.network.model.CreateReportRequest
import com.limaenaccion.core.data.session.SessionManager
import com.limaenaccion.feature_reports.data.model.ReportType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.limaenaccion.core.data.preferences.PreferencesRepository
import com.limaenaccion.core.data.preferences.PreferencesRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

class ReportRepositoryImpl(
    context: Context,
    private val apiService: ApiService = RetrofitClient.instance,
    private val reporteDao: ReporteDao = AppDatabase.getInstance(context).reporteDao(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val prefs: PreferencesRepository = PreferencesRepositoryImpl(context),
    private val colaEnvioDao: ColaEnvioDao = AppDatabase.getInstance(context).colaEnvioDao(),
    private val photoStorage: PendingPhotoStorage = FilePendingPhotoStorage(context.filesDir)
) : ReportRepository {

    companion object {
        private val syncMutex = Mutex()
    }

    private val queueProcessor by lazy {
        OfflineReportQueueProcessor(
            colaEnvioDao = colaEnvioDao,
            photoStorage = photoStorage
        )
    }

    override suspend fun publishOrQueueReport(
        type: ReportType,
        title: String,
        description: String,
        latitude: Double,
        longitude: Double,
        photoBase64: String?,
        isAnonymous: Boolean,
        reportId: String?
    ): Result<ReportPublishOutcome> = withContext(Dispatchers.IO) {
        val reporteIdFinal = reportId?.takeIf { it.isNotBlank() } ?: "rep_${System.currentTimeMillis()}"
        val payload = PendingReportPayload(
            reportId = reporteIdFinal,
            typeName = type.name,
            title = title,
            description = description,
            latitude = latitude,
            longitude = longitude,
            isAnonymous = isAnonymous
        )
        queueProcessor.publishOrQueue(payload, photoBase64) { p, photo ->
            publishReport(
                type = runCatching { ReportType.valueOf(p.typeName) }.getOrDefault(ReportType.ROBO),
                title = p.title,
                description = p.description,
                latitude = p.latitude,
                longitude = p.longitude,
                photoBase64 = photo,
                isAnonymous = p.isAnonymous,
                reportId = p.reportId
            )
        }
    }

    override suspend fun syncPendingReports(): Int = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            queueProcessor.syncPending { p, photo ->
                val reportType = runCatching { ReportType.valueOf(p.typeName) }.getOrDefault(ReportType.ROBO)
                publishReport(
                    type = reportType,
                    title = p.title,
                    description = p.description,
                    latitude = p.latitude,
                    longitude = p.longitude,
                    photoBase64 = photo,
                    isAnonymous = p.isAnonymous,
                    reportId = p.reportId
                )
            }
        }
    }

    override suspend fun publishReport(
        type: ReportType,
        title: String,
        description: String,
        latitude: Double,
        longitude: Double,
        photoBase64: String?,
        isAnonymous: Boolean,
        reportId: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        val tipoStr = type.name
        val ahora = System.currentTimeMillis()
        val doceHorasMs = 12 * 60 * 60 * 1000L
        val venceEn = ahora + doceHorasMs
        val reporteIdFinal = reportId?.takeIf { it.isNotBlank() } ?: "rep_$ahora"
        com.limaenaccion.core.util.OwnIncidentRegistry.add(reporteIdFinal)

        val currentUser = SessionManager.currentUser.value
        val isAnon = isAnonymous
        val userEmail = if (isAnon) "anonimo@limaenaccion.pe" else (currentUser?.correo?.takeIf { it.isNotBlank() } ?: "vecino.lima@gmail.com")
        val realName = currentUser?.nombreCompleto?.takeIf { it.isNotBlank() } ?: "Vecino Ciudadano"
        val userName = if (isAnon) "Vecino Anónimo" else realName

        // Teléfono público solo si el usuario lo permite (Ajustes) y el reporte no es anónimo
        val publicPhone: String? = if (isAnon) null else {
            val visible = try { prefs.phoneVisible.first() } catch (_: Exception) { false }
            if (visible) currentUser?.telefono?.takeIf { it.isNotBlank() } else null
        }

        // 1 y 2. Envío en paralelo a Firebase Cloud Firestore (con timeout) y Backend Node.js
        val (firestoreOk, backendOk) = coroutineScope {
            val firestoreDeferred = async(Dispatchers.IO) {
                try {
                    val reportDoc = hashMapOf(
                        "id" to reporteIdFinal,
                        "usuarioId" to userEmail,
                        "usuarioNombre" to userName,
                        "esAnonimo" to isAnon,
                        "usuarioTelefono" to (publicPhone ?: ""),
                        "tipo" to tipoStr,
                        "titulo" to title,
                        "descripcion" to description,
                        "latitud" to latitude,
                        "longitud" to longitude,
                        "fotoUrl" to (photoBase64 ?: ""),
                        "fotoBase64" to (photoBase64 ?: ""),
                        "creadoEn" to ahora,
                        "venceEn" to venceEn,
                        "estado" to "REPORTADO",
                        "esSos" to false,
                        "witnessCount" to 0,
                        "falseReportsCount" to 0,
                        "commentsCount" to 0
                    )
                    val sent = withTimeoutOrNull(5_000L) {
                        firestore.collection("reportes").document(reporteIdFinal).set(reportDoc).await()
                        true
                    } == true
                    if (sent) {
                        Log.d("LIMA_FIRESTORE", "✅ [FIREBASE FIRESTORE] Reporte transmitido en vivo: $reporteIdFinal ($title) por $userEmail")
                    } else {
                        Log.w("LIMA_FIRESTORE", "⚠️ [FIREBASE FIRESTORE] Timeout sin confirmación en 5s para $reporteIdFinal")
                    }
                    sent
                } catch (e: Exception) {
                    Log.w("LIMA_FIRESTORE", "⚠️ [FIREBASE FIRESTORE] Error al transmitir a Firestore (${e.message})")
                    false
                }
            }

            val backendDeferred = async(Dispatchers.IO) {
                try {
                    val request = CreateReportRequest(
                        id = reporteIdFinal,
                        tipo = tipoStr,
                        titulo = title,
                        descripcion = description,
                        latitud = latitude,
                        longitud = longitude,
                        fotoUrl = photoBase64,
                        esSos = false,
                        usuarioId = userEmail,
                        usuarioNombre = userName,
                        esAnonimo = isAnon,
                        usuarioTelefono = publicPhone
                    )
                    apiService.createReport(request)
                    Log.d("LIMA_BACKEND", "✅ [BACKEND NODE.JS] Reporte persistido en API Service: $reporteIdFinal (Autor: $userEmail)")
                    true
                } catch (e: Exception) {
                    Log.w("LIMA_BACKEND", "⚠️ [BACKEND NODE.JS] Servidor no respondió (${e.message})")
                    false
                }
            }

            firestoreDeferred.await() to backendDeferred.await()
        }

        // Honestidad: si ni Firestore ni el backend confirmaron, no reportar como "publicado"
        if (!firestoreOk && !backendOk) {
            return@withContext Result.failure(
                IOException("No se pudo confirmar la publicación con el servidor. Verifica tu conexión e intenta nuevamente.")
            )
        }

        // 3. Caché local en SQLite con Room (US-06 Caducidad 12h) solo tras confirmar envío remoto
        try {
            val entity = ReporteEntity(
                id = reporteIdFinal,
                usuarioId = userEmail,
                tipo = tipoStr,
                titulo = title,
                descripcion = description,
                latitud = latitude,
                longitud = longitude,
                fotoUri = photoBase64,
                esSos = false,
                creadoEn = ahora,
                venceEn = venceEn,
                estado = "REPORTADO"
            )
            reporteDao.insertar(entity)
            Log.d("LIMA_SQLITE", "✅ [SQLITE ROOM] Reporte guardado en caché local (expira en 12h): $reporteIdFinal")
        } catch (e: Exception) {
            Log.e("LIMA_SQLITE", "❌ [SQLITE ROOM] Error al persistir caché local: ${e.message}")
        }

        Result.success(reporteIdFinal)
    }
}
