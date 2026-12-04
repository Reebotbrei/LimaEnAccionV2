package com.limaenaccion.core.data.network.model

data class CreateReportRequest(
    val id: String? = null,
    val tipo: String,
    val titulo: String,
    val descripcion: String,
    val latitud: Double,
    val longitud: Double,
    val fotoUrl: String? = null,
    val esSos: Boolean = false,
    val usuarioId: String? = null,
    val usuarioNombre: String? = null,
    val esAnonimo: Boolean = false,
    val usuarioTelefono: String? = null,
    /** Solo SOS: teléfono para el correo a los contactos; no se publica en el reporte. */
    val telefonoContactoSos: String? = null,
    val contactosSos: List<ContactoDto>? = null
)
