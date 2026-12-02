package com.limaenaccion.core.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.limaenaccion.core.data.preferences.model.DoNotDisturbPrefs
import com.limaenaccion.feature_alerts.data.model.Incident
import java.util.Calendar

/**
 * Notificaciones locales de incidentes cercanos. Respeta: switch maestro de push, radio de alerta,
 * filtro por tipo y horario No Molestar (las alertas SOS siempre pasan).
 */
object IncidentNotifier {
    private const val CHANNEL_ID = "incidentes_cercanos"

    /** ¿La hora actual cae dentro del horario No Molestar? Soporta rangos que cruzan medianoche (22 → 7). */
    fun isInDoNotDisturbWindow(dnd: DoNotDisturbPrefs, hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean {
        if (!dnd.enabled || dnd.startHour == dnd.endHour) return false
        return if (dnd.startHour < dnd.endHour) hour in dnd.startHour until dnd.endHour
        else hour >= dnd.startHour || hour < dnd.endHour
    }

    fun shouldNotify(
        incident: Incident,
        pushEnabled: Boolean,
        radiusMeters: Int,
        allowedTypes: Set<String>,
        dnd: DoNotDisturbPrefs,
        hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): Boolean {
        if (!pushEnabled) return false
        if (incident.isSos) return true // SOS: crítico, ignora radio estricto, filtros y No Molestar
        if (incident.distanceMeters > radiusMeters) return false
        if (allowedTypes.isNotEmpty() && !allowedTypes.contains(incident.type.filterKey)) return false
        return !isInDoNotDisturbWindow(dnd, hour)
    }

    fun notify(context: Context, incident: Incident) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Incidentes cercanos", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = launch?.let {
            PendingIntent.getActivity(context, incident.id.hashCode(), it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        val title = if (incident.isSos) "🚨 ${incident.title}" else "${incident.type.label} a ${incident.distanceMeters} m"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(incident.description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(incident.description))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(incident.id.hashCode(), notification)
        } catch (_: SecurityException) { /* permiso revocado en caliente */ }
    }
}
