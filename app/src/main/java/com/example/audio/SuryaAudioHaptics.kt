package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SuryaAudioHaptics(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var soundEnabled: Boolean = true

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun playFootstep() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 95f, endHz = 45f, noiseMix = 0.35f, durationMs = 45, gain = 0.14f)
    }

    fun playCoin() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 1175f, endHz = 1760f, noiseMix = 0.04f, durationMs = 85, gain = 0.22f)
    }

    fun playJump() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 210f, endHz = 520f, noiseMix = 0.25f, durationMs = 120, gain = 0.24f)
    }

    fun playSlide() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 340f, endHz = 140f, noiseMix = 0.55f, durationMs = 130, gain = 0.22f)
    }

    fun playTurn() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 440f, endHz = 740f, noiseMix = 0.18f, durationMs = 110, gain = 0.25f)
        vibrate(20L)
    }

    fun playPowerUp() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 523f, endHz = 1318f, noiseMix = 0.10f, durationMs = 220, gain = 0.30f)
        vibrate(40L)
    }

    fun playRealmShift() {
        if (!soundEnabled) return
        playLayeredSound(startHz = 294f, endHz = 1174f, noiseMix = 0.28f, durationMs = 280, gain = 0.32f)
        vibrate(50L)
    }

    fun playStumble() {
        vibrate(85L)
        if (!soundEnabled) return
        playLayeredSound(startHz = 145f, endHz = 58f, noiseMix = 0.45f, durationMs = 240, gain = 0.38f)
    }

    fun playCrash() {
        vibrate(150L)
        if (!soundEnabled) return
        playLayeredSound(startHz = 130f, endHz = 38f, noiseMix = 0.60f, durationMs = 360, gain = 0.45f)
    }

    private fun vibrate(durationMs: Long) {
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun playLayeredSound(
        startHz: Float,
        endHz: Float,
        noiseMix: Float,
        durationMs: Int,
        gain: Float
    ) {
        scope.launch {
            try {
                val sampleRate = 22050
                val sampleCount = (sampleRate * durationMs) / 1000
                if (sampleCount <= 0) return@launch
                val pcm = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val t = i.toFloat() / sampleCount
                    val freq = startHz + (endHz - startHz) * t
                    val env = exp(-3.4f * t) * (1f - t * 0.2f)
                    phase += 2.0 * PI * freq / sampleRate
                    val tone = sin(phase).toFloat()
                    val noise = (Random.nextFloat() * 2f - 1f)
                    val mixed = tone * (1f - noiseMix) + noise * noiseMix
                    val sample = (mixed * env * gain * Short.MAX_VALUE).toInt()
                    pcm[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.setNotificationMarkerPosition(sampleCount)
                track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack?) {
                        try {
                            t?.stop()
                            t?.release()
                        } catch (_: Exception) {
                        }
                    }

                    override fun onPeriodicNotification(t: AudioTrack?) = Unit
                })
                track.play()
            } catch (_: Exception) {
            }
        }
    }
}
