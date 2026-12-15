package com.autopay.alerts.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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
 * Speaks alerts out loud on the loud speaker.
 * Engine 1: Gemini natural male voice (if enabled + key) with cache.
 * Engine 2: best male neural voice installed on the phone (auto-picked or chosen in Settings).
 */
object VoiceAnnouncer {

    private val mutex = Mutex()

    fun localeFor(lang: String): Locale = when (lang) {
        "te" -> Locale("te", "IN")
        "hi" -> Locale("hi", "IN")
        else -> Locale("en", "IN")
    }

    /** Known male Google voice codes (Speech Services by Google). */
    private val maleHints = listOf(
        "en-in-x-ene", "en-in-x-end", "en-us-x-iom", "en-us-x-iol", "en-us-x-tpd", "en-gb-x-rjs", "en-gb-x-gbd",
        "hi-in-x-hie", "hi-in-x-hid", "te-in-x-tem", "te-in-x-tmb", "te-in-x-ted", "#male", "male",
    )

    fun isLikelyMale(v: Voice): Boolean {
        val n = v.name.lowercase()
        if (n.contains("female")) return false
        return maleHints.any { n.contains(it) } || v.features?.any { it.lowercase().contains("male") && !it.lowercase().contains("female") } == true
    }

    fun voicesFor(tts: TextToSpeech, lang: String): List<Voice> {
        val all = try { tts.voices?.toList() ?: emptyList() } catch (e: Exception) { emptyList() }
        val wanted = localeFor(lang)
        return all.filter { v ->
            v.locale.language == wanted.language &&
                v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }.sortedWith(
            compareByDescending<Voice> { isLikelyMale(it) }
                .thenByDescending { it.locale.country == wanted.country }
                .thenByDescending { it.quality }
                .thenBy { it.isNetworkConnectionRequired }
                .thenBy { it.name }
        )
    }

    private fun applyVoice(tts: TextToSpeech, prefs: Prefs, lang: String) {
        val list = voicesFor(tts, lang)
        val chosen = prefs.phoneVoice(lang)?.let { name -> list.firstOrNull { it.name == name } } ?: list.firstOrNull()
        if (chosen != null) {
            try { tts.voice = chosen } catch (e: Exception) { Log.w("Voice", "set voice", e) }
        }
        // Slightly lower pitch sounds more natural for male voices
        tts.setPitch(if (chosen != null && isLikelyMale(chosen)) 0.95f else 0.9f)
    }

    /** Speak a single line with a specific phone voice (used for preview in Settings). */
    suspend fun previewPhoneVoice(context: Context, voiceName: String, lang: String) {
        speakInternal(context, forcePhone = true, forceVoice = voiceName, forceLang = lang) { l -> listOf(Phrases.test(l)) }
    }

    suspend fun speak(context: Context, build: (lang: String) -> List<String>) =
        speakInternal(context, forcePhone = false, forceVoice = null, forceLang = null, build = build)

    private suspend fun speakInternal(
        context: Context,
        forcePhone: Boolean,
        forceVoice: String?,
        forceLang: String?,
        build: (lang: String) -> List<String>,
    ) {
        val app = context.applicationContext
        val prefs = Prefs(app)
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        mutex.withLock {
            withTimeoutOrNull(70_000L) {
                var restoreVolume: Int? = null
                var focus: AudioFocusRequest? = null
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                try {
                    val volPct = prefs.effectiveVolume()
                    if (volPct <= 0) return@withTimeoutOrNull // quiet hours set to silent: notification only
                    try {
                        val cur = am.getStreamVolume(AudioManager.STREAM_ALARM)
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                        val target = Math.round(max * volPct / 100f).coerceIn(1, max)
                        if (cur != target) { restoreVolume = cur; am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }
                    } catch (e: Exception) { Log.w("Voice", "volume", e) }
                    try {
                        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build()
                        am.requestAudioFocus(focus!!)
                    } catch (e: Exception) { focus = null }

                    val lang = forceLang ?: prefs.language
                    var remaining: List<String>? = null

                    // ---- Engine 1: Gemini natural voice ----
                    if (!forcePhone && prefs.voiceEngine == "gemini" && prefs.geminiKey.isNotBlank()) {
                        val lines = build(lang).filter { it.isNotBlank() }
                        var i = 0
                        while (i < lines.size) {
                            val pcm = withTimeoutOrNull(16_000L) {
                                GeminiTts.synth(app, prefs.geminiKey, prefs.geminiModel, prefs.geminiVoice, lang, lines[i])
                            } ?: break
                            GeminiTts.play(pcm)
                            i++
                        }
                        if (i >= lines.size) return@withTimeoutOrNull
                        remaining = lines.drop(i) // fall back to phone voice for the rest
                    }

                    // ---- Engine 2: phone neural voice ----
                    withContext(Dispatchers.Main) {
                        val tts = initTts(app) ?: return@withContext
                        try {
                            val usedLang = if (setLanguage(tts, lang)) lang else { setLanguage(tts, "en"); "en" }
                            val rem = remaining
                            val lines = (rem?.takeIf { usedLang == lang } ?: build(usedLang)).filter { it.isNotBlank() }
                            if (lines.isEmpty()) return@withContext
                            if (forceVoice != null) {
                                voicesFor(tts, usedLang).firstOrNull { it.name == forceVoice }?.let { v -> try { tts.voice = v } catch (_: Exception) {} }
                            } else applyVoice(tts, prefs, usedLang)
                            tts.setAudioAttributes(attrs)
                            tts.setSpeechRate(prefs.speechRate)

                            val done = CompletableDeferred<Unit>()
                            val lastId = "u_${lines.size - 1}"
                            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {}
                                override fun onDone(utteranceId: String?) { if (utteranceId == lastId) done.complete(Unit) }
                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) { if (utteranceId == lastId) done.complete(Unit) }
                                override fun onError(utteranceId: String?, errorCode: Int) { if (utteranceId == lastId) done.complete(Unit) }
                            })
                            val params = Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM) }
                            lines.forEachIndexed { i, line ->
                                tts.speak(line, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, "u_$i")
                                tts.playSilentUtterance(400, TextToSpeech.QUEUE_ADD, "s_$i")
                            }
                            withTimeoutOrNull(12_000L + lines.sumOf { it.length } * 130L) { done.await() }
                        } catch (e: Exception) {
                            Log.e("Voice", "speak failed", e)
                        } finally {
                            try { tts.stop(); tts.shutdown() } catch (_: Exception) {}
                        }
                    }
                } catch (e: Exception) {
                    Log.e("Voice", "announce failed", e)
                } finally {
                    restoreVolume?.let { try { am.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) } catch (_: Exception) {} }
                    focus?.let { try { am.abandonAudioFocusRequest(it) } catch (_: Exception) {} }
                }
            }
        }
    }

    private fun setLanguage(tts: TextToSpeech, lang: String): Boolean {
        val r = try { tts.setLanguage(localeFor(lang)) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (lang == "en") {
                val r2 = try { tts.setLanguage(Locale.US) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
                return r2 >= TextToSpeech.LANG_AVAILABLE
            }
            return false
        }
        return true
    }

    /** Lists phone voices for Settings (initialises a temporary engine). */
    suspend fun listPhoneVoices(context: Context, lang: String): List<Voice> = withContext(Dispatchers.Main) {
        val tts = initTts(context.applicationContext) ?: return@withContext emptyList()
        try { voicesFor(tts, lang) } finally { try { tts.shutdown() } catch (_: Exception) {} }
    }

    private suspend fun initTts(ctx: Context): TextToSpeech? = withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { cont ->
            val holder = arrayOfNulls<TextToSpeech>(1)
            holder[0] = TextToSpeech(ctx) { status ->
                if (cont.isActive) {
                    if (status == TextToSpeech.SUCCESS) cont.resume(holder[0])
                    else { try { holder[0]?.shutdown() } catch (_: Exception) {}; cont.resume(null) }
                }
            }
            cont.invokeOnCancellation { try { holder[0]?.shutdown() } catch (_: Exception) {} }
        }
    }
}
