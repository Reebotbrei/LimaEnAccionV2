package com.limaenaccion.core.util

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Hashea contraseñas localmente en el dispositivo usando SHA-256 con sal aleatoria
 * para no guardar claves en texto plano dentro de SQLite / Room.
 */
object LocalPasswordHasher {

    private const val PREFIX = "sha256$"
    private const val SALT_BYTES = 16
    private val random = SecureRandom()

    fun isHashed(value: String): Boolean {
        if (!value.startsWith(PREFIX)) return false
        val parts = value.split('$')
        return parts.size == 3 && parts[1].isNotEmpty() && parts[2].length == 64
    }

    fun hash(plainPassword: String): String {
        if (plainPassword.isEmpty() || isHashed(plainPassword)) return plainPassword
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val digest = sha256(salt, plainPassword.toByteArray(Charsets.UTF_8))
        return "$PREFIX${salt.toHex()}$${digest.toHex()}"
    }

    fun verify(plainPassword: String, storedValue: String): Boolean {
        if (storedValue.isEmpty()) return false
        if (isHashed(storedValue)) {
            val parts = storedValue.split('$')
            val salt = parts[1].fromHexOrNull() ?: return false
            val expected = parts[2].fromHexOrNull() ?: return false
            val actual = sha256(salt, plainPassword.toByteArray(Charsets.UTF_8))
            return MessageDigest.isEqual(actual, expected)
        }
        // Compatibilidad con cuentas locales guardadas antes de activar el hashing
        return MessageDigest.isEqual(
            storedValue.toByteArray(Charsets.UTF_8),
            plainPassword.toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256(salt: ByteArray, passwordBytes: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(passwordBytes)
        return md.digest()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i -> substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
