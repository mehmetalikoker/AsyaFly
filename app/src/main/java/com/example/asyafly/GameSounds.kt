package com.example.asyafly

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Kısa efektleri kodla üretir; ses dosyası gerekmez. */
class GameSounds {
    private val flap = tone(0.09f, 0.25f) { t -> 320f + 1800f * t }
    private val rim = tone(0.16f, 0.35f) { 760f }
    private val floor = tone(0.18f, 0.5f) { t -> 260f - 700f * t }
    private val score = tone(0.35f, 0.4f) { t -> if (t < 0.09f) 784f else 1047f }
    private val miss = tone(0.22f, 0.3f) { t -> if (t < 0.09f) 392f else 294f }
    private val countdown = List(Tuning.COUNTDOWN_SECONDS) { i -> tone(0.2f, 0.6f) { 600f + 90f * i } }
    private val timeUp = tone(1.2f, 0.6f) { t ->
        when {
            t < 0.18f -> 1047f
            t < 0.36f -> 784f
            t < 0.54f -> 659f
            else -> 523f
        }
    }
    private val perfect = tone(0.5f, 0.45f) { t ->
        when {
            t < 0.08f -> 784f
            t < 0.16f -> 988f
            t < 0.24f -> 1175f
            else -> 1568f
        }
    }

    fun flap() = play(flap)
    fun rim() = play(rim)
    fun floor() = play(floor)
    /** Süre azaldıkça tizleşen bip. */
    fun countdown(secondsLeft: Int) = play(countdown[(Tuning.COUNTDOWN_SECONDS - secondsLeft).coerceIn(countdown.indices)])
    fun timeUp() = play(timeUp)
    fun miss() = play(miss)
    fun score(clean: Boolean) = play(if (clean) perfect else score)

    fun release() = (countdown + listOf(flap, rim, floor, score, miss, timeUp, perfect)).forEach { it?.release() }

    private fun play(track: AudioTrack?) {
        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) return
        track.stop()
        track.reloadStaticData()
        track.play()
    }

    private fun tone(seconds: Float, volume: Float, frequency: (Float) -> Float): AudioTrack? {
        val count = (RATE * seconds).toInt()
        var phase = 0.0
        val samples = ShortArray(count) { i ->
            val t = i / RATE.toFloat()
            phase += 2 * PI * frequency(t) / RATE
            val attack = minOf(1f, i / 100f)
            val release = minOf(1f, (count - i) / 200f)
            (sin(phase) * exp(-3f * t / seconds) * attack * release * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return try {
            createTrack(samples)
        } catch (e: UnsupportedOperationException) {
            // Ses sistemi hazır değilse oyun çökmesin, bu efekt sessiz kalsın.
            Log.w("GameSounds", "Ses oluşturulamadı", e)
            null
        }
    }

    private fun createTrack(samples: ShortArray): AudioTrack =
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .also { it.write(samples, 0, samples.size) }

    private companion object {
        const val RATE = 22050
    }
}
