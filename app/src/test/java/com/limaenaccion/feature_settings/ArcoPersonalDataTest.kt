package com.limaenaccion.feature_settings

import com.limaenaccion.feature_settings.presentation.PersonalDataSummary
import com.limaenaccion.feature_settings.presentation.SUPPORT_ARCO_EMAIL
import com.limaenaccion.feature_settings.presentation.buildArcoAccessEmailBody
import com.limaenaccion.feature_settings.presentation.buildArcoAccessEmailSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcoPersonalDataTest {

    @Test
    fun supportEmailAndSubjectAreConfiguredCorrectly() {
        assertEquals("soportelimaenaccion@gmail.com", SUPPORT_ARCO_EMAIL)
        val subject = buildArcoAccessEmailSubject()
        assertTrue(subject.contains("ARCO"))
        assertTrue(subject.contains("Lima en Acción"))
    }

    @Test
    fun buildArcoAccessEmailBodyIncludesLegalBasisAndUserFields() {
        val summary = PersonalDataSummary(
            fullName = "María Quispe Rojas",
            dni = "71234567",
            gender = "Femenino",
            email = "maria@gmail.com",
            phoneNumber = "987654321",
            district = "San Juan de Lurigancho",
            neighborhood = "Caja de Agua",
            trustedContacts = listOf("Carlos Quispe (Hermano) · 999888777"),
            localReportsCount = 2
        )

        val body = buildArcoAccessEmailBody(summary)

        assertTrue(body.contains("Ley N° 29733"))
        assertTrue(body.contains("D.S. N° 016-2024-JUS"))
        assertTrue(body.contains("María Quispe Rojas"))
        assertTrue(body.contains("71234567"))
        assertTrue(body.contains("maria@gmail.com"))
        assertTrue(body.contains("987654321"))
        assertTrue(body.contains("Caja de Agua, San Juan de Lurigancho"))
        assertTrue(body.contains("Contactos de confianza en dispositivo: 1"))
    }

    @Test
    fun buildArcoAccessEmailBodyHandlesEmptyFieldsGracefully() {
        val body = buildArcoAccessEmailBody(PersonalDataSummary())

        assertTrue(body.contains("Nombre completo: No registrado"))
        assertTrue(body.contains("DNI: No registrado"))
        assertTrue(body.contains("Correo registrado: No registrado"))
        assertTrue(body.contains("Celular: No registrado"))
        assertTrue(body.contains("Zona registrada: No registrado"))
    }
}
