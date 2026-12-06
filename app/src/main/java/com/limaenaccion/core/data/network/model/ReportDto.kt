package com.limaenaccion.core.data.network.model

data class ReportDto(
    val id: String,
    val usuarioId: String,
    val tipo: String,
    val titulo: String,
    val descripcion: String,
    val latitud: Double,
    val longitud: Double,
    val fotoUrl: String? = null,
    val estado: String,
    val esSos: Boolean = false,
    val creadoEn: String,
    val venceEn: String
)

data class SosNotificacionesDto(
    val correosEnviados: Int = 0,
    val correosFallidos: Int = 0,
    val totalConCorreo: Int = 0,
    val correosPendientes: Int = 0,
    val limiteAlcanzado: Boolean = false
)

/** Enlace público de ubicación en vivo de un SOS (el token solo lo conocen el usuario y sus contactos). */
data class SeguimientoDto(
    val token: String = "",
    val url: String = ""
)

data class SosLocationRequest(
    val token: String,
    val latitud: Double,
    val longitud: Double,
    val precision: Double? = null
)

data class SosTokenRequest(val token: String)

data class ReportResponse(
    val status: String,
    val message: String,
    val data: ReportDto,
    val notificaciones: SosNotificacionesDto? = null,
    val seguimiento: SeguimientoDto? = null
)

data class ReportListResponse(
    val status: String,
    val total: Int,
    val data: List<ReportDto>
)
