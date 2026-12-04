package com.limaenaccion.feature_sos.presentation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.limaenaccion.R

/**
 * Alarma audible/vibración del SOS activo.
 * Sonido: sirena propia de la app (res/raw/sos_siren.wav), igual en todos los teléfonos.
 * Si no se pudiera reproducir, se usa el tono de alarma del sistema como respaldo.
 * - overrideSilent = true: suena por el canal de ALARMA al volumen máximo (aunque el teléfono esté en silencio).
 * - overrideSilent = false: usa el canal de timbre, que respeta el modo silencio/vibración del teléfono.
 */
class SosAlarm(private val context: Context) {
    private var player: MediaPlayer? = null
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
        val attrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (!playSiren(attrs)) playSystemTone(attrs)
        // Con "Anular silencio" desactivado, un teléfono en modo silencio total tampoco vibra
        if (overrideSilent || audio.ringerMode != AudioManager.RINGER_MODE_SILENT) vibrate(true)
    }

    private fun playSiren(attrs: AudioAttributes): Boolean = try {
        player = MediaPlayer().apply {
            setAudioAttributes(attrs)
            setDataSource(context, Uri.parse("android.resource://${context.packageName}/${R.raw.sos_siren}"))
            isLooping = true
            prepare()
            start()
        }
        true
    } catch (_: Exception) {
        player?.release()
        player = null
        false
    }

    private fun playSystemTone(attrs: AudioAttributes) {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        try {
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                audioAttributes = attrs
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        } catch (_: Exception) { ringtone = null }
    }

    fun stop() {
        try { player?.stop() } catch (_: IllegalStateException) { }
        player?.release()
        player = null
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
