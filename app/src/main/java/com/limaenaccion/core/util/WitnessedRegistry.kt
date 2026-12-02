package com.limaenaccion.core.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Registro compartido de incidentes confirmados ("Yo también lo vi") entre lista y detalle. */
object WitnessedRegistry {
    private val _ids = MutableStateFlow<Set<String>>(emptySet())
    val ids: StateFlow<Set<String>> = _ids.asStateFlow()

    fun contains(id: String): Boolean = _ids.value.contains(id)

    fun setWitnessed(id: String, witnessed: Boolean) {
        _ids.update { current -> if (witnessed) current + id else current - id }
    }
}
