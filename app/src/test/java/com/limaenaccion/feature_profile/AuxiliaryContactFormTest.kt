package com.limaenaccion.feature_profile

import androidx.sqlite.db.SupportSQLiteDatabase
import com.limaenaccion.core.data.local.AppDatabase
import com.limaenaccion.feature_profile.presentation.AddAuxiliaryContactUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class AuxiliaryContactFormTest {

    private fun form(name: String = "María Pérez", phone: String = "945182736", email: String = "") =
        AddAuxiliaryContactUiState(fullName = name, phoneNumber = phone, email = email)

    @Test fun validWithoutEmail() {
        assertTrue(form().isFormValid)
    }

    @Test fun validWithEmail() {
        assertTrue(form(email = "maria@gmail.com").isFormValid)
        assertTrue(form(email = "  maria@gmail.com  ").isFormValid)
    }

    @Test fun invalidEmailRejected() {
        assertFalse(form(email = "maria").isFormValid)
        assertFalse(form(email = "maria@gmail").isFormValid)
        assertFalse(form(email = "ma ria@gmail.com").isFormValid)
    }

    @Test fun phoneMustBePeruvianMobile() {
        assertFalse(form(phone = "87654321").isFormValid)   // 8 dígitos
        assertFalse(form(phone = "887654321").isFormValid)  // no empieza en 9
        assertFalse(form(phone = "987654321").isFormValid)  // secuencia descendente falsa
        assertFalse(form(phone = "999999999").isFormValid)  // dígitos repetidos
        assertFalse(form(phone = "912345678").isFormValid)  // secuencia ascendente falsa
        assertFalse(form(phone = "909090909").isFormValid)  // patrón alternado falso
    }

    @Test fun nameNeedsThreeCharacters() {
        assertFalse(form(name = " Al ").isFormValid)
    }

    @Test fun migration6to7AddsEmailColumnWithoutDroppingData() {
        val executed = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") executed += args!![0] as String
            null
        } as SupportSQLiteDatabase

        AppDatabase.MIGRATION_6_7.migrate(db)

        assertEquals(6, AppDatabase.MIGRATION_6_7.startVersion)
        assertEquals(7, AppDatabase.MIGRATION_6_7.endVersion)
        assertEquals(listOf("ALTER TABLE contacto_auxilio ADD COLUMN correo TEXT NOT NULL DEFAULT ''"), executed)
    }
}
