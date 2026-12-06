package com.limaenaccion.core.util

/**
 * Validador estricto de celulares personales peruanos (9 dígitos, inicio en 9).
 * Bloquea números de emergencia y patrones falsos frecuentes (dígitos repetidos,
 * secuencias consecutivas y alternancias de dos dígitos).
 */
object PeruvianPhoneValidator {

    private val EMERGENCY_NUMBERS = setOf("105", "106", "115", "116", "119", "911")

    fun normalize(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 11 && digits.startsWith("519")) {
            digits.substring(2)
        } else {
            digits
        }
    }

    fun validate(raw: String): String? {
        val digits = normalize(raw)
        if (digits.isEmpty()) {
            return "Ingresa un número de celular"
        }
        if (digits in EMERGENCY_NUMBERS) {
            return "No ingreses líneas de emergencia; usa un celular personal"
        }
        if (!digits.startsWith("9")) {
            return "El celular peruano debe iniciar con 9"
        }
        if (digits.length != 9) {
            return "El celular debe tener 9 dígitos"
        }

        val tail = digits.drop(1)
        if (tail.toSet().size == 1) {
            return "Ingresa un número de celular real (no dígitos repetidos)"
        }

        val tailDigits = tail.map { it.digitToInt() }
        val diffs = tailDigits.zipWithNext { a, b -> b - a }.toSet()
        if (diffs == setOf(1) || diffs == setOf(-1)) {
            return "Ingresa un número de celular real (no secuencias consecutivas)"
        }

        val altFull = digits[0] == digits[2] &&
            digits.indices.all { idx -> digits[idx] == digits[idx % 2] }
        val altTail = tail.chunked(2).toSet().size == 1
        if (altFull || altTail) {
            return "Ingresa un número de celular real (patrón no válido)"
        }

        return null
    }

    fun isValid(raw: String): Boolean = validate(raw) == null

    fun validateContactPhone(
        raw: String,
        ownPhone: String?,
        existingPhones: Collection<String>
    ): String? {
        val formatError = validate(raw)
        if (formatError != null) return formatError

        val normalized = normalize(raw)
        val ownNormalized = ownPhone?.let(::normalize).orEmpty()
        if (ownNormalized.isNotEmpty() && normalized == ownNormalized) {
            return "No puedes registrar tu propio número como contacto de auxilio"
        }

        if (existingPhones.any { normalize(it) == normalized }) {
            return "Este número ya está registrado en otro contacto de auxilio"
        }

        return null
    }
}
