package com.autopay.alerts.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Natural human voice via the Gemini API (free key from Google AI Studio).
 * Only the short alert sentence is sent (e.g. "Netflix, 499 rupees will be debited tomorrow") —
 * never SMS text, account numbers or balances. Audio is cached so repeated reminders work offline.
 */
object GeminiTts {

    val maleVoices = listOf("Charon", "Orus", "Fenrir", "Puck", "Iapetus", "Algenib", "Achird", "Alnilam", "Rasalgethi", "Sadaltager", "Schedar", "Umbriel", "Enceladus", "Algieba")
    val models = listOf("gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts", "gemini-2.5-pro-preview-tts")

    data class Pcm(val data: ByteArray, val sampleRate: Int)

    /** Human-readable reason for the last failure (shown in Settings). */
    @Volatile var lastError: String? = null

    private fun styleFor(lang: String) = when (lang) {
        "te" -> "Read this Telugu sentence aloud like a native Telugu speaking man from Andhra Pradesh, with natural, clear pronunciation and a calm, friendly tone. Read numbers in Telugu"
        "hi" -> "Read this Hindi sentence aloud like a native Hindi speaking man, with natural clear pronunciation and a calm, friendly tone"
        else -> "Read this aloud in a warm, clear, natural Indian English male voice, like a friendly bank assistant. Pronounce letters in acronyms separately"
    }

    private fun cacheFile(ctx: Context, key: String): File {
        val dir = File(ctx.cacheDir, "tts").apply { mkdirs() }
        val h = MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, "$h.pcm")
    }

    suspend fun synth(ctx: Context, apiKey: String, model: String, voice: String, lang: String, text: String): Pcm? =
        withContext(Dispatchers.IO) {
            val cacheKey = "$model|$voice|$lang|$text"
            val f = cacheFile(ctx, cacheKey)
            if (f.exists() && f.length() > 1000) {
                return@withContext Pcm(f.readBytes(), 24000)
            }
            val tryModels = listOf(model) + models.filter { it != model }
            for (m in tryModels) {
                val res = try {
                    request(apiKey, m, voice, lang, text) ?: request(apiKey, m, voice, lang, text, queryAuth = true)
                } catch (e: Exception) {
                    lastError = if (e is java.net.UnknownHostException || e is java.net.SocketTimeoutException) "No internet connection" else (e.message ?: e.javaClass.simpleName)
                    Log.w("GeminiTts", "request $m", e); null
                }
                if (res == null && (lastError?.contains("expired") == true || lastError?.startsWith("No internet") == true)) break
                if (res != null) {
                    try {
                        // keep cache small
                        f.parentFile?.listFiles()?.sortedBy { it.lastModified() }?.dropLast(80)?.forEach { it.delete() }
                        if (res.sampleRate == 24000) f.writeBytes(res.data)
                    } catch (_: Exception) {}
                    return@withContext res
                }
            }
            null
        }

    private fun request(apiKey: String, model: String, voice: String, lang: String, text: String, queryAuth: Boolean = false): Pcm? {
        val base = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val url = URL(if (queryAuth) base + "?key=" + java.net.URLEncoder.encode(apiKey, "UTF-8") else base)
        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "${styleFor(lang)}: $text")))))
            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))
                put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice))))
            })
        }
        val c = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 6000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (!queryAuth) setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            if (code != 200) {
                val err = c.errorStream?.bufferedReader()?.readText().orEmpty()
                val msg = try { JSONObject(err).getJSONObject("error").optString("message") } catch (_: Exception) { "" }
                lastError = when {
                    code == 429 -> "Free daily limit reached. Phone voice will be used until it resets."
                    msg.contains("expired", true) -> "Google says: key expired. In aistudio.google.com/apikey create a key with NO expiry (or longer expiry) and paste it again."
                    code == 404 -> "Model not available: $model"
                    else -> "Google says (HTTP $code): ${msg.take(160)}"
                }
                Log.w("GeminiTts", "HTTP $code $err".take(400))
                return null
            }
            val json = JSONObject(c.inputStream.bufferedReader().readText())
            val parts = json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                val inline = p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data") ?: continue
                val mime = inline.optString("mimeType", inline.optString("mime_type", ""))
                val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
                val data = Base64.decode(inline.getString("data"), Base64.DEFAULT)
                if (data.size > 1000) { lastError = null; return Pcm(data, rate) }
            }
            return null
        } finally {
            c.disconnect()
        }
    }

    /** Plays 16-bit mono PCM on the alarm stream (loud speaker) and waits until done. */
    suspend fun play(pcm: Pcm) = withContext(Dispatchers.IO) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(pcm.sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack(attrs, fmt, pcm.data.size, AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE)
        try {
            track.write(pcm.data, 0, pcm.data.size)
            track.play()
            val ms = pcm.data.size / 2 * 1000L / pcm.sampleRate
            delay(ms + 250)
        } finally {
            try { track.stop() } catch (_: Exception) {}
            track.release()
        }
    }
}
