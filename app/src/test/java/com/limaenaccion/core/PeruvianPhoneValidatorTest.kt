package com.limaenaccion.core

import com.limaenaccion.core.util.PeruvianPhoneValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeruvianPhoneValidatorTest {

    @Test
    fun acceptsValidPeruvianMobileNumbersAndNormalizesPrefix51() {
        assertTrue(PeruvianPhoneValidator.isValid("945182736"))
        assertTrue(PeruvianPhoneValidator.isValid("+51 945 182 736"))
        assertEquals("945182736", PeruvianPhoneValidator.normalize("+51 945 182 736"))
    }

    @Test
    fun rejectsRepeatedSequencesAlternatingAndEmergencyNumbers() {
        val invalidNumbers = listOf(
            "",
            "105",
            "106",
            "116",
            "911",
            "845182736",
            "94518273",
            "999999999",
            "900000000",
            "911111111",
            "912345678",
            "987654321",
            "901234567",
            "923456789",
            "976543210",
            "909090909",
            "919191919",
            "912121212"
        )
        for (number in invalidNumbers) {
            assertFalse("Debió rechazar $number", PeruvianPhoneValidator.isValid(number))
            assertNotNull(PeruvianPhoneValidator.validate(number))
        }
    }

    @Test
    fun validateContactPhoneBlocksOwnNumberAndDuplicates() {
        val ownError = PeruvianPhoneValidator.validateContactPhone(
            raw = "+51 945 182 736",
            ownPhone = "945182736",
            existingPhones = listOf("954321876")
        )
        assertNotNull(ownError)
        assertTrue(ownError!!.contains("propio"))

        val dupError = PeruvianPhoneValidator.validateContactPhone(
            raw = "954321876",
            ownPhone = "945182736",
            existingPhones = listOf("+51 954 321 876")
        )
        assertNotNull(dupError)
        assertTrue(dupError!!.contains("otro contacto"))

        val valid = PeruvianPhoneValidator.validateContactPhone(
            raw = "932617485",
            ownPhone = "945182736",
            existingPhones = listOf("954321876")
        )
        assertNull(valid)
    }
}
