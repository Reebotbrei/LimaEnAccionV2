package com.limaenaccion.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.limaenaccion.core.data.local.entities.ColaEnvioEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ColaEnvioDao {

    @Query("SELECT * FROM cola_envio ORDER BY ultimoIntentoEn ASC, id ASC")
    fun obtenerPendientes(): List<ColaEnvioEntity>

    @Query("SELECT * FROM cola_envio ORDER BY ultimoIntentoEn ASC, id ASC")
    fun observarPendientes(): Flow<List<ColaEnvioEntity>>

    @Query("SELECT COUNT(*) FROM cola_envio")
    fun observarCantidadPendientes(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cola_envio")
    fun contarPendientes(): Int

    @Query("SELECT * FROM cola_envio WHERE reporteId = :reporteId LIMIT 1")
    fun obtenerPorReporteId(reporteId: String): ColaEnvioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertar(item: ColaEnvioEntity): Long

    @Query("UPDATE cola_envio SET intentos = intentos + 1, ultimoIntentoEn = :ahora WHERE id = :id")
    fun registrarIntento(id: Long, ahora: Long): Int

    @Query("DELETE FROM cola_envio WHERE id = :id")
    fun eliminarPorId(id: Long): Int

    @Query("DELETE FROM cola_envio WHERE reporteId = :reporteId")
    fun eliminarPorReporteId(reporteId: String): Int

    @Query("DELETE FROM cola_envio")
    fun eliminarTodos(): Int
}
