package com.limaenaccion.feature_reports.data.repository

import com.google.gson.Gson
import com.limaenaccion.core.data.local.dao.ColaEnvioDao
import com.limaenaccion.core.data.local.entities.ColaEnvioEntity
import java.io.File

enum class ReportPublishOutcome {
    PUBLISHED_ONLINE,
    QUEUED_OFFLINE
}

data class PendingReportPayload(
    val reportId: String,
    val typeName: String,
    val title: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val isAnonymous: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

interface PendingPhotoStorage {
    fun save(reportId: String, photoBase64: String): String?
    fun load(path: String): String?
    fun delete(path: String)
}

/**
 * Persiste fotos base64 en archivos locales para evitar superar el límite de CursorWindow en SQLite (2 MB).
 */
class FilePendingPhotoStorage(private val baseDir: File) : PendingPhotoStorage {
    private val photosDir: File
        get() = File(baseDir, "pending_report_photos").apply { if (!exists()) mkdirs() }

    override fun save(reportId: String, photoBase64: String): String? {
        val safeName = reportId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(photosDir, "$safeName.b64")
        return try {
            target.writeText(photoBase64, Charsets.UTF_8)
            target.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    override fun load(path: String): String? {
        return try {
            val file = File(path)
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    override fun delete(path: String) {
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }
}

class OfflineReportQueueProcessor(
    private val colaEnvioDao: ColaEnvioDao,
    private val photoStorage: PendingPhotoStorage,
    private val gson: Gson = Gson(),
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {

    suspend fun publishOrQueue(
        payload: PendingReportPayload,
        photoBase64: String?,
        publishRemote: suspend (PendingReportPayload, String?) -> Result<String>
    ): Result<ReportPublishOutcome> {
        val remoteResult = publishRemote(payload, photoBase64)
        if (remoteResult.isSuccess) {
            colaEnvioDao.obtenerPorReporteId(payload.reportId)?.let { existing ->
                existing.fotoLocalUri?.let(photoStorage::delete)
                colaEnvioDao.eliminarPorId(existing.id)
            }
            return Result.success(ReportPublishOutcome.PUBLISHED_ONLINE)
        }

        return try {
            val existing = colaEnvioDao.obtenerPorReporteId(payload.reportId)
            val photoPath = if (!photoBase64.isNullOrBlank()) {
                photoStorage.save(payload.reportId, photoBase64) ?: existing?.fotoLocalUri
            } else {
                existing?.fotoLocalUri?.let(photoStorage::delete)
                null
            }
            val json = gson.toJson(payload)
            colaEnvioDao.insertar(
                ColaEnvioEntity(
                    id = existing?.id ?: 0L,
                    reporteId = payload.reportId,
                    operacion = "CREAR",
                    datosJson = json,
                    fotoLocalUri = photoPath,
                    intentos = existing?.intentos ?: 0,
                    ultimoIntentoEn = nowProvider()
                )
            )
            Result.success(ReportPublishOutcome.QUEUED_OFFLINE)
        } catch (e: Exception) {
            Result.failure(remoteResult.exceptionOrNull() ?: e)
        }
    }

    suspend fun syncPending(
        publishRemote: suspend (PendingReportPayload, String?) -> Result<String>
    ): Int {
        val pending = colaEnvioDao.obtenerPendientes()
        var syncedCount = 0

        for (item in pending) {
            val payload = try {
                gson.fromJson(item.datosJson, PendingReportPayload::class.java)
            } catch (_: Exception) {
                null
            }

            if (payload == null || payload.reportId.isBlank()) {
                item.fotoLocalUri?.let(photoStorage::delete)
                colaEnvioDao.eliminarPorId(item.id)
                continue
            }

            val photoBase64 = item.fotoLocalUri?.let(photoStorage::load)
            val result = publishRemote(payload, photoBase64)
            if (result.isSuccess) {
                colaEnvioDao.eliminarPorId(item.id)
                item.fotoLocalUri?.let(photoStorage::delete)
                syncedCount += 1
            } else {
                colaEnvioDao.registrarIntento(item.id, nowProvider())
                break
            }
        }

        return syncedCount
    }
}
