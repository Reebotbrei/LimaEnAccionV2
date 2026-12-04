package com.limaenaccion.core.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.limaenaccion.core.data.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

data class DeviceLocationResult(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val isExactGps: Boolean
)

object DeviceLocationProvider {

    private const val TAG = "LOCATION_PROVIDER"

    // Coordenadas por defecto (Centro de Lima Metropolitana) solo como último recurso
    const val DEFAULT_LIMA_LAT = -12.046374
    const val DEFAULT_LIMA_LNG = -77.042793

    /** Última posición GPS real obtenida en esta sesión (null si aún no hay). */
    @Volatile
    var lastKnownLatLng: Pair<Double, Double>? = null

    /** Distancia en metros entre dos puntos (fórmula de haversine). */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Int {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2)
        return (r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))).toInt()
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Obtiene la ubicación precisa del dispositivo físico usando FusedLocationProviderClient
     * con fallback automático a última ubicación, LocationManager y centroide de distrito de usuario.
     */
    @SuppressLint("MissingPermission")
    suspend fun getBestLocation(
        context: Context,
        // Las ubicaciones "guardadas" (lastLocation / getLastKnownLocation) pueden tener horas: se descartan
        // si son más viejas que esto. Antes se aceptaban sin mirar la edad y el GPS "te dejaba" donde
        // estuviste la última vez (p. ej. en casa) aunque ya estuvieras en otro lugar.
        maxAgeMs: Long = 10 * 60_000L,
        highAccuracyTimeoutMs: Long = 4_500L
    ): DeviceLocationResult = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) {
            Log.w(TAG, "No se tienen permisos de ubicación otorgados")
            return@withContext fallbackDistrictLocation(context)
        }

        fun isFresh(loc: Location?): Boolean {
            if (loc == null || !isValidCoord(loc.latitude, loc.longitude)) return false
            val ageMs = (SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1_000_000L
            return ageMs in 0..maxAgeMs
        }

        var foundLocation: Location? = null

        // 1. Lectura actual con Fused: primero alta precisión (GPS); si no llega a tiempo (interiores),
        //    precisión balanceada (WiFi/antenas), que responde más rápido.
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            for ((priority, timeout) in listOf(
                Priority.PRIORITY_HIGH_ACCURACY to highAccuracyTimeoutMs,
                Priority.PRIORITY_BALANCED_POWER_ACCURACY to 4_000L
            )) {
                val cts = CancellationTokenSource()
                val loc = withTimeoutOrNull(timeout) {
                    fusedClient.getCurrentLocation(priority, cts.token).await()
                }
                if (loc == null) cts.cancel()
                if (loc != null && isValidCoord(loc.latitude, loc.longitude)) {
                    foundLocation = loc
                    Log.d(TAG, "✅ Ubicación actual (prioridad $priority): ${loc.latitude}, ${loc.longitude}")
                    break
                }
            }

            // Respaldo: última ubicación de Play Services, solo si es reciente
            if (foundLocation == null) {
                val last = fusedClient.lastLocation.await()
                if (isFresh(last)) foundLocation = last
            }
        } catch (e: Exception) {
            Log.w(TAG, "Aviso FusedLocationProviderClient: ${e.message}")
        }

        // 2. Si falló Fused, LocationManager nativo (también solo si es reciente)
        if (foundLocation == null) {
            try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val gpsLoc = try { lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (_: Exception) { null }
                val netLoc = try { lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) } catch (_: Exception) { null }

                foundLocation = listOf(gpsLoc, netLoc).filter { isFresh(it) }.maxByOrNull { it!!.elapsedRealtimeNanos }
                if (foundLocation != null) {
                    Log.d(TAG, "✅ Ubicación reciente desde LocationManager: ${foundLocation.latitude}, ${foundLocation.longitude}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error LocationManager: ${e.message}")
            }
        }

        // 3. Si se obtuvo una ubicación válida de hardware real
        if (foundLocation != null && isValidCoord(foundLocation.latitude, foundLocation.longitude)) {
            val lat = foundLocation.latitude
            val lng = foundLocation.longitude
            val address = reverseGeocode(context, lat, lng)
            lastKnownLatLng = lat to lng
            return@withContext DeviceLocationResult(
                latitude = lat,
                longitude = lng,
                address = address,
                isExactGps = true
            )
        }

        // 4. Último recurso: usar el distrito configurado en el perfil del usuario activo
        fallbackDistrictLocation(context)
    }

    /**
     * Resuelve una dirección legible a partir de coordenadas GPS usando Geocoder
     */
    fun reverseGeocode(context: Context, latitude: Double, longitude: Double): String {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                val calle = addr.thoroughfare ?: addr.featureName ?: ""
                val distrito = addr.subLocality ?: addr.locality ?: ""
                val ciudad = addr.adminArea ?: "Lima"

                val parts = mutableListOf<String>()
                if (calle.isNotBlank()) parts.add(calle)
                if (distrito.isNotBlank()) parts.add(distrito)
                if (parts.isEmpty()) parts.add(ciudad)

                return parts.joinToString(", ")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Geocoder no disponible: ${e.message}")
        }

        // Si Geocoder falla (sin internet), calcular el distrito más cercano en Lima
        val closestDistrict = findClosestDistrict(latitude, longitude)
        return if (closestDistrict != null) {
            "$closestDistrict, Lima (GPS: ${String.format(Locale.US, "%.4f, %.4f", latitude, longitude)})"
        } else {
            "Ubicación GPS (${String.format(Locale.US, "%.4f, %.4f", latitude, longitude)})"
        }
    }

    /**
     * Convierte una dirección de texto a coordenadas sin amarrar distritos
     */
    suspend fun forwardGeocode(context: Context, addressQuery: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        if (addressQuery.trim().length < 3) return@withContext null
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val cleanQuery = if (addressQuery.contains("Lima", ignoreCase = true) || addressQuery.contains("Perú", ignoreCase = true)) {
                addressQuery
            } else {
                "$addressQuery, Lima, Perú"
            }

            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocationName(cleanQuery, 1)
            if (!results.isNullOrEmpty()) {
                val match = results[0]
                return@withContext Pair(match.latitude, match.longitude)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error forward geocoding: ${e.message}")
        }
        null
    }

    private fun fallbackDistrictLocation(context: Context): DeviceLocationResult {
        val userDistrict = SessionManager.currentUser.value?.distrito?.trim()
        val districtData = LimaLocations.DISTRICTS_DATA.firstOrNull {
            it.name.equals(userDistrict, ignoreCase = true)
        }

        return if (districtData != null) {
            DeviceLocationResult(
                latitude = districtData.latitude,
                longitude = districtData.longitude,
                address = "${districtData.name}, Lima",
                isExactGps = false
            )
        } else {
            DeviceLocationResult(
                latitude = DEFAULT_LIMA_LAT,
                longitude = DEFAULT_LIMA_LNG,
                address = "Lima Metropolitana, Lima",
                isExactGps = false
            )
        }
    }

    private fun isValidCoord(lat: Double, lng: Double): Boolean {
        return lat != 0.0 && lng != 0.0 && lat in -90.0..90.0 && lng in -180.0..180.0
    }

    private fun findClosestDistrict(lat: Double, lng: Double): String? {
        var minDistance = Double.MAX_VALUE
        var bestDistrict: String? = null

        for (d in LimaLocations.DISTRICTS_DATA) {
            val dLat = d.latitude - lat
            val dLng = d.longitude - lng
            val dist = (dLat * dLat) + (dLng * dLng)
            if (dist < minDistance) {
                minDistance = dist
                bestDistrict = d.name
            }
        }
        return bestDistrict
    }
}
