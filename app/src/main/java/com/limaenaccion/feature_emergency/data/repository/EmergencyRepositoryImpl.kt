package com.limaenaccion.feature_emergency.data.repository

import android.util.Log
import com.limaenaccion.core.data.network.ApiService
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.feature_emergency.data.model.EmergencyContact
import com.limaenaccion.feature_emergency.data.model.EmergencyContactType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repositorio real del directorio oficial de emergencias.
 * Consume GET /api/v1/emergencias/directorio del backend Node.js y mantiene respaldo offline
 * con las líneas nacionales oficiales del Perú (105, 106, 115, 116, 119) si no hay señal.
 */
class EmergencyRepositoryImpl(
    private val apiService: ApiService = RetrofitClient.instance
) : EmergencyRepository {

    override suspend fun getEmergencyDirectory(): List<EmergencyContact> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getEmergencyDirectory()
            val mapped = response.data
                .filter { it.nombre.isNotBlank() && it.telefono.isNotBlank() }
                .map { dto ->
                    EmergencyContact(
                        id = dto.id.ifBlank { dto.telefono },
                        name = dto.nombre,
                        phoneNumber = dto.telefono,
                        type = mapType(dto.tipo)
                    )
                }
            if (mapped.isNotEmpty()) return@withContext mapped
        } catch (e: Exception) {
            Log.w("EMERGENCY_REPO", "Sin conexión al backend para directorio, usando líneas nacionales offline: ${e.message}")
        }
        OFFLINE_OFFICIAL_NUMBERS
    }

    private fun mapType(raw: String): EmergencyContactType = when (raw.trim().uppercase()) {
        "MEDICO", "SAMU" -> EmergencyContactType.SAMU
        "BOMBEROS" -> EmergencyContactType.BOMBEROS
        "POLICIA", "POLICIA_NACIONAL", "PNP" -> EmergencyContactType.POLICIA_NACIONAL
        "DEFENSA_CIVIL" -> EmergencyContactType.DEFENSA_CIVIL
        "EMERGENCIA_NACIONAL" -> EmergencyContactType.EMERGENCIA_NACIONAL
        else -> EmergencyContactType.CONTACTO_VECINAL
    }

    companion object {
        private val OFFLINE_OFFICIAL_NUMBERS = listOf(
            EmergencyContact("samu", "SAMU", "106", EmergencyContactType.SAMU),
            EmergencyContact("bomberos", "Bomberos", "116", EmergencyContactType.BOMBEROS),
            EmergencyContact("pnp", "Policía Nacional", "105", EmergencyContactType.POLICIA_NACIONAL),
            EmergencyContact("defensa_civil", "Defensa Civil", "115", EmergencyContactType.DEFENSA_CIVIL),
            EmergencyContact("emergencia_nacional", "Emergencia Nacional", "119", EmergencyContactType.EMERGENCIA_NACIONAL)
        )
    }
}
