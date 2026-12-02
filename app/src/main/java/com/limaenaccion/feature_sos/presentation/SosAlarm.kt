package com.limaenaccion.feature_sos.presentation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Alarma audible/vibración del SOS activo.
 * - overrideSilent = true: suena por el canal de ALARMA al volumen máximo (aunque el teléfono esté en silencio).
 * - overrideSilent = false: usa el canal de timbre, que respeta el modo silencio/vibración del teléfono.
 */
class SosAlarm(private val context: Context) {
    private var ringtone: Ringtone? = null
    private var previousAlarmVolume: Int? = null

    fun start(overrideSilent: Boolean) {
        stop()
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val usage = if (overrideSilent) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_RINGTONE
        if (overrideSilent) {
            try {
                val previous = audio.getStreamVolume(AudioManager.STREAM_ALARM)
                audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
                previousAlarmVolume = previous
            } catch (_: SecurityException) {
                // No Molestar en silencio total sin ACCESS_NOTIFICATION_POLICY: se sigue con el volumen actual
            }
        }
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        try {
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        } catch (_: Exception) { ringtone = null }
        // Con "Anular silencio" desactivado, un teléfono en modo silencio total tampoco vibra
        if (overrideSilent || audio.ringerMode != AudioManager.RINGER_MODE_SILENT) vibrate(true)
    }

    fun stop() {
        ringtone?.stop()
        ringtone = null
        previousAlarmVolume?.let {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            try { audio.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) } catch (_: SecurityException) { }
        }
        previousAlarmVolume = null
        vibrate(false)
    }

    @Suppress("DEPRECATION")
    private fun vibrate(on: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator ?: return
        if (!on) { vibrator.cancel(); return }
        val pattern = longArrayOf(0, 600, 400)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            vibrator.vibrate(pattern, 0)
        }
    }
}
