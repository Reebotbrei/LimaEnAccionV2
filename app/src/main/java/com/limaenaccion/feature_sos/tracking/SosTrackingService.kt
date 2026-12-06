package com.limaenaccion.feature_sos.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.limaenaccion.core.data.network.RetrofitClient
import com.limaenaccion.core.data.network.model.SosLocationRequest
import com.limaenaccion.core.data.network.model.SosTokenRequest
import com.limaenaccion.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import retrofit2.HttpException

/**
 * Comparte la ubicación en vivo mientras el SOS está activo.
 * Corre como servicio en primer plano (notificación fija "SOS activo") para que siga enviando la posición
 * aunque la pantalla se apague o el usuario cambie de app. Se detiene al desactivar el SOS, desde la
 * notificación, cuando el servidor indica que el seguimiento terminó, o a las 3 horas.
 */
class SosTrackingService : Service() {

    companion object {
        private const val TAG = "SOS_TRACKING"
        private const val ACTION_START = "com.limaenaccion.sos.TRACKING_START"
        private const val ACTION_STOP = "com.limaenaccion.sos.TRACKING_STOP"
        private const val EXTRA_SOS_ID = "sos_id"
        private const val EXTRA_TOKEN = "token"
        private const val CHANNEL_ID = "sos_seguimiento"
        private const val NOTIFICATION_ID = 4401
        private const val INTERVAL_MS = 10_000L
        private const val MAX_DURATION_MS = 3 * 60 * 60 * 1000L

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        /** Debe llamarse con la app en primer plano (pantalla SOS visible). */
        fun start(context: Context, sosId: String, token: String) {
            if (!hasLocationPermission(context)) {
                Log.w(TAG, "Sin permiso de ubicación: no se inicia el seguimiento en vivo")
                return
            }
            val intent = Intent(context, SosTrackingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SOS_ID, sosId)
                .putExtra(EXTRA_TOKEN, token)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo iniciar el seguimiento: ${e.message}")
            }
        }

        fun stop(context: Context) {
            try {
                context.startService(Intent(context, SosTrackingService::class.java).setAction(ACTION_STOP))
            } catch (e: Exception) {
                // Con la app en segundo plano Android puede impedir startService: se detiene directamente
                context.stopService(Intent(context, SosTrackingService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var sosId: String? = null
    private var token: String? = null
    private var updatesActive = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let(::send)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finishTracking()
            return START_NOT_STICKY
        }

        val newSosId = intent?.getStringExtra(EXTRA_SOS_ID)
        val newToken = intent?.getStringExtra(EXTRA_TOKEN)
        if (newSosId.isNullOrBlank() || newToken.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }
        sosId = newSosId
        token = newToken

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo pasar a primer plano: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        startLocationUpdates()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ finishTracking() }, MAX_DURATION_MS)
        // Si Android mata el servicio, lo recrea con el mismo intent (mismo SOS y token)
        return START_REDELIVER_INTENT
    }

    private fun startLocationUpdates() {
        if (updatesActive) return
        if (!hasLocationPermission(this)) {
            stopSelf()
            return
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MS)
            .setMinUpdateIntervalMillis(5_000L)
            .build()
        try {
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            updatesActive = true
            Log.d(TAG, "Seguimiento en vivo iniciado para $sosId")
        } catch (e: SecurityException) {
            Log.w(TAG, "Permiso de ubicación revocado: ${e.message}")
            stopSelf()
        }
    }

    private fun send(location: Location) {
        val id = sosId ?: return
        val tk = token ?: return
        scope.launch {
            try {
                RetrofitClient.instance.updateSosLocation(
                    id,
                    SosLocationRequest(
                        token = tk,
                        latitud = location.latitude,
                        longitud = location.longitude,
                        precision = if (location.hasAccuracy()) location.accuracy.toDouble() else null
                    )
                )
            } catch (e: HttpException) {
                // 404/409: el seguimiento ya no existe o fue finalizado (p. ej. desde otro dispositivo)
                if (e.code() == 404 || e.code() == 409) {
                    Log.i(TAG, "El servidor cerró el seguimiento (${e.code()}); se detiene")
                    handler.post { stopEverything() }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Sin red para enviar la ubicación; se reintentará con la siguiente: ${e.message}")
            }
        }
    }

    private fun finishTracking() {
        val id = sosId
        val tk = token
        if (id != null && tk != null) {
            // Ámbito propio: debe completarse aunque el servicio se destruya
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    RetrofitClient.instance.finishSosTracking(id, SosTokenRequest(tk))
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo avisar el fin del seguimiento: ${e.message}")
                }
            }
        }
        stopEverything()
    }

    private fun stopEverything() {
        if (updatesActive) {
            fused.removeLocationUpdates(callback)
            updatesActive = false
        }
        handler.removeCallbacksAndMessages(null)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (updatesActive) fused.removeLocationUpdates(callback)
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "SOS: ubicación en vivo", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Se muestra mientras compartes tu ubicación en vivo con tus contactos durante un SOS."
                }
            )
        }
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, SosTrackingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("SOS activo · compartiendo ubicación en vivo")
            .setContentText("Tus contactos ven tu posición en tiempo real. Toca \"Detener\" cuando estés a salvo.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openApp)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", stop)
            .build()
    }
}
