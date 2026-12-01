package com.autopay.alerts.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.autopay.alerts.data.Prefs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Speaks alerts out loud through the phone speaker. Works from receivers (via goAsync)
 * and from the UI. Falls back to English if the chosen language voice is not installed.
 */
object VoiceAnnouncer {

    private val mutex = Mutex()

    suspend fun speak(context: Context, build: (lang: String) -> List<String>) {
        val app = context.applicationContext
        val prefs = Prefs(app)
        mutex.withLock {
            withTimeoutOrNull(50_000L) {
                withContext(Dispatchers.Main) {
                    val tts = initTts(app) ?: return@withContext
                    val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    var restoreVolume: Int? = null
                    var focus: AudioFocusRequest? = null
                    try {
                        val wanted = prefs.language
                        val lang = if (setLanguage(tts, wanted)) wanted else {
                            setLanguage(tts, "en"); "en"
                        }
                        val lines = build(lang).filter { it.isNotBlank() }
                        if (lines.isEmpty()) return@withContext

                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                        tts.setAudioAttributes(attrs)
                        tts.setSpeechRate(prefs.speechRate)

                        if (prefs.loudMode) {
                            try {
                                val cur = am.getStreamVolume(AudioManager.STREAM_ALARM)
                                val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                                if (cur < max) {
                                    restoreVolume = cur
                                    am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
                                }
                            } catch (e: Exception) {
                                Log.w("Voice", "volume boost failed", e)
                            }
                        }
                        try {
                            focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                                .setAudioAttributes(attrs).build()
                            am.requestAudioFocus(focus)
                        } catch (e: Exception) {
                            focus = null
                        }

                        val done = CompletableDeferred<Unit>()
                        val lastId = "u_${lines.size - 1}"
                        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) {
                                if (utteranceId == lastId) done.complete(Unit)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                if (utteranceId == lastId) done.complete(Unit)
                            }
                            override fun onError(utteranceId: String?, errorCode: Int) {
                                if (utteranceId == lastId) done.complete(Unit)
                            }
                        })
                        val params = Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM) }
                        lines.forEachIndexed { i, line ->
                            tts.speak(line, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, "u_$i")
                            tts.playSilentUtterance(350, TextToSpeech.QUEUE_ADD, "s_$i")
                        }
                        withTimeoutOrNull(12_000L + lines.sumOf { it.length } * 120L) { done.await() }
                    } catch (e: Exception) {
                        Log.e("Voice", "speak failed", e)
                    } finally {
                        restoreVolume?.let {
                            try { am.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) } catch (_: Exception) {}
                        }
                        focus?.let { try { am.abandonAudioFocusRequest(it) } catch (_: Exception) {} }
                        try { tts.stop(); tts.shutdown() } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    private fun setLanguage(tts: TextToSpeech, lang: String): Boolean {
        val locale = when (lang) {
            "te" -> Locale("te", "IN")
            "hi" -> Locale("hi", "IN")
            else -> Locale("en", "IN")
        }
        val r = try { tts.setLanguage(locale) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (lang == "en") {
                val r2 = try { tts.setLanguage(Locale.US) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
                return r2 >= TextToSpeech.LANG_AVAILABLE
            }
            return false
        }
        return true
    }

    private suspend fun initTts(ctx: Context): TextToSpeech? = withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { cont ->
            val holder = arrayOfNulls<TextToSpeech>(1)
            holder[0] = TextToSpeech(ctx) { status ->
                if (cont.isActive) {
                    if (status == TextToSpeech.SUCCESS) {
                        cont.resume(holder[0])
                    } else {
                        try { holder[0]?.shutdown() } catch (_: Exception) {}
                        cont.resume(null)
                    }
                }
            }
            cont.invokeOnCancellation { try { holder[0]?.shutdown() } catch (_: Exception) {} }
        }
    }
}
