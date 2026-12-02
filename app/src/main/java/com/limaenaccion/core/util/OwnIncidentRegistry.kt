package com.limaenaccion.core.util

import java.util.concurrent.ConcurrentHashMap

/** IDs de reportes/SOS creados desde este dispositivo, para no notificar al usuario de sus propios incidentes. */
object OwnIncidentRegistry {
    private val ids: MutableSet<String> = ConcurrentHashMap.newKeySet()
    fun add(id: String) { ids.add(id) }
    fun contains(id: String): Boolean = ids.contains(id)
}
