package com.limaenaccion.feature_profile.data.model

data class AuxiliaryContact(
    val id: String,
    val name: String,
    val relationship: String,
    val phoneNumber: String,
    val email: String = ""
)