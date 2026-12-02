package com.limaenaccion.core

import com.limaenaccion.core.data.preferences.model.DoNotDisturbPrefs
import com.limaenaccion.core.util.IncidentNotifier
import com.limaenaccion.feature_alerts.data.model.Incident
import com.limaenaccion.feature_alerts.data.model.IncidentType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncidentNotifierTest {
    private fun incident(distance: Int = 300, type: IncidentType = IncidentType.ROBO, sos: Boolean = false) = Incident(
        id = "1", type = type, title = "t", description = "d", reportedBy = "x", location = "l",
        distanceMeters = distance, reportedAt = "ahora", status = "s", mapX = 0f, mapY = 0f, isSos = sos
    )

    private val types = setOf("ROBO")
    private val noDnd = DoNotDisturbPrefs(enabled = false)
    private val night = DoNotDisturbPrefs(enabled = true, startHour = 22, endHour = 7)

    @Test fun dndWindowCrossesMidnight() {
        assertTrue(IncidentNotifier.isInDoNotDisturbWindow(night, 23))
        assertTrue(IncidentNotifier.isInDoNotDisturbWindow(night, 3))
        assertFalse(IncidentNotifier.isInDoNotDisturbWindow(night, 7))
        assertFalse(IncidentNotifier.isInDoNotDisturbWindow(night, 12))
    }

    @Test fun pushOffBlocksEverything() {
        assertFalse(IncidentNotifier.shouldNotify(incident(sos = true), false, 1000, types, noDnd, 12))
    }

    @Test fun radiusAndTypeFilterApply() {
        assertTrue(IncidentNotifier.shouldNotify(incident(), true, 1000, types, noDnd, 12))
        assertFalse(IncidentNotifier.shouldNotify(incident(distance = 2000), true, 1000, types, noDnd, 12))
        assertFalse(IncidentNotifier.shouldNotify(incident(type = IncidentType.INCENDIO), true, 1000, types, noDnd, 12))
    }

    @Test fun unusualActivityRespectsSospechosoToggle() {
        val unusual = incident(type = IncidentType.ACTIVIDAD_INUSUAL)
        assertFalse(IncidentNotifier.shouldNotify(unusual, true, 1000, setOf("ROBO"), noDnd, 12))
        assertTrue(IncidentNotifier.shouldNotify(unusual, true, 1000, setOf("SOSPECHOSO"), noDnd, 12))
    }

    @Test fun haversineIsRealDistance() {
        val d = com.limaenaccion.core.util.DeviceLocationProvider.distanceMeters(-12.0, -77.0, -12.0, -76.99)
        assertTrue(d in 1000..1100) // ~0.01° de longitud a esta latitud ≈ 1.09 km
    }

    @Test fun dndBlocksNormalButNotSos() {
        assertFalse(IncidentNotifier.shouldNotify(incident(), true, 1000, types, night, 23))
        assertTrue(IncidentNotifier.shouldNotify(incident(sos = true), true, 1000, types, night, 23))
    }
}
