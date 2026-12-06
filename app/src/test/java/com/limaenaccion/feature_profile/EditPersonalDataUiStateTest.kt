package com.limaenaccion.feature_profile

import com.limaenaccion.feature_profile.presentation.EditPersonalDataUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditPersonalDataUiStateTest {

    @Test
    fun validNameAndRealPhoneEnableSave() {
        val state = EditPersonalDataUiState(
            fullName = "María Quispe",
            dni = "71234567",
            email = "maria@gmail.com",
            phoneNumber = "945182736"
        )
        assertTrue(state.isFormValid)
    }

    @Test
    fun shortNameOrFakePhoneDisablesSave() {
        assertFalse(EditPersonalDataUiState(fullName = "Ma", phoneNumber = "945182736").isFormValid)
        assertFalse(EditPersonalDataUiState(fullName = "María Quispe", phoneNumber = "").isFormValid)
        assertFalse(EditPersonalDataUiState(fullName = "María Quispe", phoneNumber = "999999999").isFormValid)
        assertFalse(EditPersonalDataUiState(fullName = "María Quispe", phoneNumber = "987654321").isFormValid)
        assertFalse(EditPersonalDataUiState(fullName = "María Quispe", phoneNumber = "912345678").isFormValid)
    }
}
