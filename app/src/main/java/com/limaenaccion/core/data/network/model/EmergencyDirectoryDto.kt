package com.limaenaccion.core.data.network.model

data class EmergencyContactDto(
    val id: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val tipo: String = ""
)

data class EmergencyDirectoryResponse(
    val status: String = "success",
    val data: List<EmergencyContactDto> = emptyList()
)
