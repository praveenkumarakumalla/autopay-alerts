package com.autopay.alerts.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Tiny UI sounds synthesised in code (no audio files): a soft "blip" and a success "chime".
 * Quiet, short, and silent when the phone is on silent / vibrate or the user turned them off.
 */
object SoundFx {
    private const val RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastBlip = 0L

    fun enabled(ctx: Context): Boolean {
        val on = ctx.getSharedPreferences("autopay_prefs", Context.MODE_PRIVATE).getBoolean("sound_fx", true)
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return on && am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun tone(notes: List<Triple<Double, Int, Int>>, volume: Float): ShortArray {
        // notes: (frequency Hz, startMs, durationMs) — soft bell-like envelope with a touch of harmonic
        val totalMs = notes.maxOf { it.second + it.third } + 60
        val buf = FloatArray(RATE * totalMs / 1000)
        for ((f, start, dur) in notes) {
            val s0 = RATE * start / 1000
            val n = RATE * dur / 1000
            for (i in 0 until n) {
                val t = i.toDouble() / RATE
                val attack = (i / (RATE * 0.006)).coerceAtMost(1.0)
                val env = attack * exp(-t * 7.5)
                val v = sin(2 * PI * f * t) * 0.8 + sin(2 * PI * f * 2 * t) * 0.15 + sin(2 * PI * f * 3 * t) * 0.05
                val idx = s0 + i
                if (idx < buf.size) buf[idx] += (v * env).toFloat()
            }
        }
        val peak = buf.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1f)
        return ShortArray(buf.size) { (buf[it] / peak * volume * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun play(ctx: Context, pcm: ShortArray) {
        scope.launch {
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val fmt = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                val track = AudioTrack(attrs, fmt, pcm.size * 2, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE)
                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay(pcm.size * 1000L / RATE + 100)
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    /** Soft rising blip — e.g. a new bank found. Throttled. */
    fun blip(ctx: Context) {
        val now = System.currentTimeMillis()
        if (now - lastBlip < 180 || !enabled(ctx)) return
        lastBlip = now
        play(ctx, tone(listOf(Triple(1318.5, 0, 90), Triple(1975.5, 45, 110)), 0.22f))
    }

    /** Gentle success chime (C6 – E6 – G6 – C7 arpeggio). */
    fun chime(ctx: Context) {
        if (!enabled(ctx)) return
        play(ctx, tone(listOf(Triple(1046.5, 0, 500), Triple(1318.5, 90, 500), Triple(1568.0, 180, 600), Triple(2093.0, 280, 800)), 0.30f))
    }
}
