package com.limaenaccion.core

import com.limaenaccion.core.util.LocalPasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPasswordHasherTest {

    @Test
    fun hashesWithRandomSaltAndVerifiesCorrectPassword() {
        val h1 = LocalPasswordHasher.hash("ClaveSegura1")
        val h2 = LocalPasswordHasher.hash("ClaveSegura1")

        assertTrue(LocalPasswordHasher.isHashed(h1))
        assertTrue(LocalPasswordHasher.isHashed(h2))
        assertNotEquals("ClaveSegura1", h1)
        assertNotEquals(h1, h2)
        assertTrue(LocalPasswordHasher.verify("ClaveSegura1", h1))
        assertFalse(LocalPasswordHasher.verify("OtraClave", h1))
    }

    @Test
    fun avoidsDoubleHashingAndSupportsLegacyPlaintextVerification() {
        val hashed = LocalPasswordHasher.hash("MiClave123")
        assertEquals(hashed, LocalPasswordHasher.hash(hashed))

        assertTrue(LocalPasswordHasher.verify("Legacy123", "Legacy123"))
        assertFalse(LocalPasswordHasher.verify("Wrong", "Legacy123"))
        assertFalse(LocalPasswordHasher.verify("Anything", ""))
    }
}
