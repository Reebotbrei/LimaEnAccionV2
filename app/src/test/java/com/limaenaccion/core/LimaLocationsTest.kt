package com.limaenaccion.core

import com.limaenaccion.core.util.LimaLocations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LimaLocationsTest {
    @Test fun genericLimaIsNotCercado() {
        assertNull(LimaLocations.findMatchingDistrict("Lima"))
        assertNull(LimaLocations.findMatchingDistrict("Provincia de Lima"))
        assertNull(LimaLocations.findMatchingDistrict("Municipalidad Metropolitana de Lima"))
    }

    @Test fun realDistrictsMatch() {
        assertEquals("San Juan de Lurigancho", LimaLocations.findMatchingDistrict("San Juan de Lurigancho"))
        assertEquals("San Juan de Miraflores", LimaLocations.findMatchingDistrict("San Juan de Miraflores"))
        assertEquals("Miraflores", LimaLocations.findMatchingDistrict("Miraflores"))
        assertEquals("Rímac", LimaLocations.findMatchingDistrict("Rimac")) // sin tilde
        assertEquals("Lima (Cercado)", LimaLocations.findMatchingDistrict("Cercado de Lima"))
    }

    @Test fun neighborhoodTextIsNotADistrict() {
        assertNull(LimaLocations.findMatchingDistrict("Canto Grande 3 Etapa"))
        assertNull(LimaLocations.findMatchingDistrict("San")) // antes coincidía por contains inverso
    }

    @Test fun closestDistrictByCoordinates() {
        // Cerca del centro registrado de SJL
        assertEquals("San Juan de Lurigancho", LimaLocations.closestDistrict(-11.99, -77.00))
        // Lejos de Lima (Arequipa)
        assertNull(LimaLocations.closestDistrict(-16.40, -71.54))
    }
}
