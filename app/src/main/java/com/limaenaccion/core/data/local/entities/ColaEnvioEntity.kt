package com.limaenaccion.core.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.limaenaccion.feature_reports.data.model.ColaEnvio

@Entity(tableName = "cola_envio")
data class ColaEnvioEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val reporteId: String,
    val operacion: String = "CREAR",
    val datosJson: String,
    val fotoLocalUri: String? = null,
    val intentos: Int = 0,
    val ultimoIntentoEn: Long = System.currentTimeMillis()
) {
    fun toDomain(): ColaEnvio = ColaEnvio(
        id = id,
        reporteId = reporteId,
        operacion = operacion,
        datosJson = datosJson,
        fotoLocalUri = fotoLocalUri,
        intentos = intentos,
        ultimoIntentoEn = ultimoIntentoEn
    )
}
