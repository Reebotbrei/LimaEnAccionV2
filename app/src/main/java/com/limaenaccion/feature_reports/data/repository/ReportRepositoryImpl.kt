package com.limaenaccion.feature_reports.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.dao.ReporteDao
import com.limaenaccion.core.data.local.entities.ReporteEntity
import com.limaenaccion.core.data.network.ApiService
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.core.data.network.model.CreateReportRequest
import com.limaenaccion.core.data.session.SessionManager
import com.limaenaccion.feature_reports.data.model.ReportType
import kotlinx.coroutines.Dispatchers
import com.limaenaccion.core.data.preferences.PreferencesRepository
import com.limaenaccion.core.data.preferences.PreferencesRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class ReportRepositoryImpl(
    context: Context,
    private val apiService: ApiService = RetrofitClient.instance,
    private val reporteDao: ReporteDao = AppDatabase.getInstance(context).reporteDao(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val prefs: PreferencesRepository = PreferencesRepositoryImpl(context)
) : ReportRepository {

    override suspend fun publishReport(
        type: ReportType,
        title: String,
        description: String,
        latitude: Double,
        longitude: Double,
        photoBase64: String?,
        isAnonymous: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val tipoStr = type.name
        val ahora = System.currentTimeMillis()
        val doceHorasMs = 12 * 60 * 60 * 1000L
        val venceEn = ahora + doceHorasMs
        val reporteIdFinal = "rep_$ahora"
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

        // 1. Persistencia NoSQL en tiempo real en Firebase Cloud Firestore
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
            firestore.collection("reportes").document(reporteIdFinal).set(reportDoc).await()
            Log.d("LIMA_FIRESTORE", "✅ [FIREBASE FIRESTORE] Reporte transmitido en vivo: $reporteIdFinal ($title) por $userEmail")
        } catch (e: Exception) {
            Log.w("LIMA_FIRESTORE", "⚠️ [FIREBASE FIRESTORE] Error al transmitir a Firestore (${e.message}). Continuando con respaldos...")
        }

        // 2. Persistencia remota en el Backend (Node.js por Retrofit)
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
        } catch (e: Exception) {
            Log.w("LIMA_BACKEND", "⚠️ [BACKEND NODE.JS] Servidor no respondió (${e.message}). Continuando con guardado local.")
        }

        // 3. Persistencia local en SQLite con Room (US-06 Caducidad 12h)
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
            Log.d("LIMA_SQLITE", "✅ [SQLITE ROOM] Reporte guardado localmente (expira en 12h): $reporteIdFinal")
        } catch (e: Exception) {
            Log.e("LIMA_SQLITE", "❌ [SQLITE ROOM] Error al persistir reporte local: ${e.message}")
        }

        Result.success(reporteIdFinal)
    }
}
