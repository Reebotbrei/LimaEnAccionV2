package com.limaenaccion.feature_reports

import androidx.sqlite.db.SupportSQLiteDatabase
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.core.data.local.dao.ColaEnvioDao
import com.limaenaccion.core.data.local.entities.ColaEnvioEntity
import com.limaenaccion.feature_reports.data.repository.OfflineReportQueueProcessor
import com.limaenaccion.feature_reports.data.repository.PendingPhotoStorage
import com.limaenaccion.feature_reports.data.repository.PendingReportPayload
import com.limaenaccion.feature_reports.data.repository.ReportPublishOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

private class FakeColaEnvioDao : ColaEnvioDao {
    private val items = mutableListOf<ColaEnvioEntity>()
    private val flow = MutableStateFlow<List<ColaEnvioEntity>>(emptyList())
    private var nextId = 1L

    private fun emit() {
        flow.value = items.sortedWith(compareBy<ColaEnvioEntity> { it.ultimoIntentoEn }.thenBy { it.id })
    }

    override fun obtenerPendientes(): List<ColaEnvioEntity> =
        items.sortedWith(compareBy<ColaEnvioEntity> { it.ultimoIntentoEn }.thenBy { it.id })

    override fun observarPendientes(): Flow<List<ColaEnvioEntity>> = flow

    override fun observarCantidadPendientes(): Flow<Int> = flow.map { it.size }

    override fun contarPendientes(): Int = items.size

    override fun obtenerPorReporteId(reporteId: String): ColaEnvioEntity? =
        items.firstOrNull { it.reporteId == reporteId }

    override fun insertar(item: ColaEnvioEntity): Long {
        val assignedId = if (item.id == 0L) nextId++ else item.id
        val stored = item.copy(id = assignedId)
        val idx = items.indexOfFirst { it.id == assignedId }
        if (idx >= 0) items[idx] = stored else items.add(stored)
        emit()
        return assignedId
    }

    override fun registrarIntento(id: Long, ahora: Long): Int {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return 0
        val current = items[idx]
        items[idx] = current.copy(intentos = current.intentos + 1, ultimoIntentoEn = ahora)
        emit()
        return 1
    }

    override fun eliminarPorId(id: Long): Int {
        val removed = items.removeAll { it.id == id }
        if (removed) emit()
        return if (removed) 1 else 0
    }

    override fun eliminarPorReporteId(reporteId: String): Int {
        val before = items.size
        items.removeAll { it.reporteId == reporteId }
        emit()
        return before - items.size
    }

    override fun eliminarTodos(): Int {
        val count = items.size
        items.clear()
        emit()
        return count
    }
}

private class InMemoryPendingPhotoStorage : PendingPhotoStorage {
    val files = mutableMapOf<String, String>()

    override fun save(reportId: String, photoBase64: String): String {
        val path = "mem://pending/$reportId.b64"
        files[path] = photoBase64
        return path
    }

    override fun load(path: String): String? = files[path]

    override fun delete(path: String) {
        files.remove(path)
    }
}

class OfflineReportQueueTest {

    private fun samplePayload(id: String = "rep_1001") = PendingReportPayload(
        reportId = id,
        typeName = "ROBO",
        title = "Robo · Ocurriendo Ahora",
        description = "Incidente de prueba",
        latitude = -12.0195,
        longitude = -77.0142,
        isAnonymous = false,
        createdAt = 1000L
    )

    @Test
    fun publishOnlineSucceedsWithoutQueuing() = runBlocking {
        val dao = FakeColaEnvioDao()
        val storage = InMemoryPendingPhotoStorage()
        val processor = OfflineReportQueueProcessor(dao, storage)

        val result = processor.publishOrQueue(samplePayload(), "foto_base64") { payload, _ ->
            Result.success(payload.reportId)
        }

        assertTrue(result.isSuccess)
        assertEquals(ReportPublishOutcome.PUBLISHED_ONLINE, result.getOrNull())
        assertEquals(0, dao.contarPendientes())
        assertTrue(storage.files.isEmpty())
    }

    @Test
    fun publishFailureQueuesReportAndPhotoInRoom() = runBlocking {
        val dao = FakeColaEnvioDao()
        val storage = InMemoryPendingPhotoStorage()
        val processor = OfflineReportQueueProcessor(dao, storage, nowProvider = { 5000L })

        val result = processor.publishOrQueue(samplePayload("rep_off_1"), "foto_123") { _, _ ->
            Result.failure(IOException("Sin red"))
        }

        assertTrue(result.isSuccess)
        assertEquals(ReportPublishOutcome.QUEUED_OFFLINE, result.getOrNull())
        assertEquals(1, dao.contarPendientes())
        val stored = dao.obtenerPorReporteId("rep_off_1")
        assertNotNull(stored)
        assertEquals("CREAR", stored?.operacion)
        assertEquals("mem://pending/rep_off_1.b64", stored?.fotoLocalUri)
        assertEquals("foto_123", storage.files["mem://pending/rep_off_1.b64"])
    }

    @Test
    fun reQueuingSameReportIdUpdatesWithoutDuplicating() = runBlocking {
        val dao = FakeColaEnvioDao()
        val storage = InMemoryPendingPhotoStorage()
        val processor = OfflineReportQueueProcessor(dao, storage)

        processor.publishOrQueue(samplePayload("rep_dup"), "foto_a") { _, _ ->
            Result.failure(IOException("Sin red"))
        }
        processor.publishOrQueue(samplePayload("rep_dup").copy(title = "Actualizado"), "foto_b") { _, _ ->
            Result.failure(IOException("Sin red"))
        }

        assertEquals(1, dao.contarPendientes())
        assertEquals("foto_b", storage.files["mem://pending/rep_dup.b64"])
        assertTrue(dao.obtenerPorReporteId("rep_dup")?.datosJson?.contains("Actualizado") == true)
    }

    @Test
    fun syncPendingResendsSameReportIdAndPhotoThenClearsQueue() = runBlocking {
        val dao = FakeColaEnvioDao()
        val storage = InMemoryPendingPhotoStorage()
        val processor = OfflineReportQueueProcessor(dao, storage)

        processor.publishOrQueue(samplePayload("rep_sync_1"), "foto_sync") { _, _ ->
            Result.failure(IOException("Sin red"))
        }

        val sentPayloads = mutableListOf<Pair<String, String?>>()
        val synced = processor.syncPending { payload, photo ->
            sentPayloads.add(payload.reportId to photo)
            Result.success(payload.reportId)
        }

        assertEquals(1, synced)
        assertEquals(listOf("rep_sync_1" to "foto_sync"), sentPayloads)
        assertEquals(0, dao.contarPendientes())
        assertNull(dao.obtenerPorReporteId("rep_sync_1"))
        assertTrue(storage.files.isEmpty())
    }

    @Test
    fun syncPendingStopsAndIncrementsAttemptsWhenStillOffline() = runBlocking {
        val dao = FakeColaEnvioDao()
        val storage = InMemoryPendingPhotoStorage()
        var now = 1000L
        val processor = OfflineReportQueueProcessor(dao, storage, nowProvider = { now })

        processor.publishOrQueue(samplePayload("rep_fail_1"), null) { _, _ ->
            Result.failure(IOException("Sin red"))
        }
        now = 2000L
        processor.publishOrQueue(samplePayload("rep_fail_2"), null) { _, _ ->
            Result.failure(IOException("Sin red"))
        }

        now = 9000L
        val attemptsMade = mutableListOf<String>()
        val synced = processor.syncPending { payload, _ ->
            attemptsMade.add(payload.reportId)
            Result.failure(IOException("Sigue sin red"))
        }

        assertEquals(0, synced)
        assertEquals(listOf("rep_fail_1"), attemptsMade)
        assertEquals(2, dao.contarPendientes())
        val first = dao.obtenerPorReporteId("rep_fail_1")
        val second = dao.obtenerPorReporteId("rep_fail_2")
        assertEquals(1, first?.intentos)
        assertEquals(9000L, first?.ultimoIntentoEn)
        assertEquals(0, second?.intentos)
        assertFalse(dao.obtenerPendientes().isEmpty())
    }

    @Test
    fun migration7to8CreatesColaEnvioTableWithoutDroppingData() {
        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") executed += args!![0] as String
            null
        } as SupportSQLiteDatabase

        AppDatabase.MIGRATION_7_8.migrate(db)

        assertEquals(7, AppDatabase.MIGRATION_7_8.startVersion)
        assertEquals(8, AppDatabase.MIGRATION_7_8.endVersion)
        assertEquals(1, executed.size)
        assertTrue(executed[0].contains("CREATE TABLE IF NOT EXISTS `cola_envio`"))
        assertTrue(executed[0].contains("`reporteId` TEXT NOT NULL"))
        assertTrue(executed[0].contains("`fotoLocalUri` TEXT,"))
    }
}
