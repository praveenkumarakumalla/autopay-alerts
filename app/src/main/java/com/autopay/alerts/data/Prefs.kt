package com.autopay.alerts.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("autopay_prefs", Context.MODE_PRIVATE)

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    var voiceEnabled: Boolean
        get() = sp.getBoolean("voice_enabled", true)
        set(v) = sp.edit().putBoolean("voice_enabled", v).apply()

    var voiceCredit: Boolean
        get() = sp.getBoolean("voice_credit", true)
        set(v) = sp.edit().putBoolean("voice_credit", v).apply()

    var voiceDebit: Boolean
        get() = sp.getBoolean("voice_debit", true)
        set(v) = sp.edit().putBoolean("voice_debit", v).apply()

    var voiceReminder: Boolean
        get() = sp.getBoolean("voice_reminder", true)
        set(v) = sp.edit().putBoolean("voice_reminder", v).apply()

    var voiceFraud: Boolean
        get() = sp.getBoolean("voice_fraud", true)
        set(v) = sp.edit().putBoolean("voice_fraud", v).apply()

    /** Voice alert volume 0–100 (% of the phone's alarm volume range). */
    var alertVolume: Int
        get() = sp.getInt("alert_volume", 80)
        set(v) = sp.edit().putInt("alert_volume", v.coerceIn(0, 100)).apply()

    var quietEnabled: Boolean
        get() = sp.getBoolean("quiet_on", true)
        set(v) = sp.edit().putBoolean("quiet_on", v).apply()

    var quietStart: Int
        get() = sp.getInt("quiet_start", 22)
        set(v) = sp.edit().putInt("quiet_start", v.coerceIn(0, 23)).apply()

    var quietEnd: Int
        get() = sp.getInt("quiet_end", 7)
        set(v) = sp.edit().putInt("quiet_end", v.coerceIn(0, 23)).apply()

    /** Volume during quiet hours (0 = silent, notification only). */
    var quietVolume: Int
        get() = sp.getInt("quiet_volume", 20)
        set(v) = sp.edit().putInt("quiet_volume", v.coerceIn(0, 100)).apply()

    fun inQuietHours(hour: Int = java.time.LocalTime.now().hour): Boolean {
        if (!quietEnabled) return false
        val s = quietStart; val e = quietEnd
        return if (s == e) false else if (s < e) hour in s until e else hour >= s || hour < e
    }

    /** Volume to use right now (respects quiet hours). */
    fun effectiveVolume(): Int = if (inQuietHours()) quietVolume else alertVolume

    var loudMode: Boolean
        get() = sp.getBoolean("loud_mode", true)
        set(v) = sp.edit().putBoolean("loud_mode", v).apply()

    /** "en", "te" or "hi" */
    var language: String
        get() = sp.getString("language", "en") ?: "en"
        set(v) = sp.edit().putString("language", v).apply()

    var reminderHour: Int
        get() = sp.getInt("reminder_hour", 9)
        set(v) = sp.edit().putInt("reminder_hour", v.coerceIn(0, 23)).apply()

    var eveningReminder: Boolean
        get() = sp.getBoolean("evening_reminder", true)
        set(v) = sp.edit().putBoolean("evening_reminder", v).apply()

    var speechRate: Float
        get() = sp.getFloat("speech_rate", 0.95f)
        set(v) = sp.edit().putFloat("speech_rate", v).apply()

    var soundFx: Boolean
        get() = sp.getBoolean("sound_fx", true)
        set(v) = sp.edit().putBoolean("sound_fx", v).apply()

    /** "phone" (offline Android voice) or "gemini" (natural AI voice, needs key + internet) */
    var voiceEngine: String
        get() = sp.getString("voice_engine", "phone") ?: "phone"
        set(v) = sp.edit().putString("voice_engine", v).apply()

    var geminiKey: String
        get() = sp.getString("gemini_key", "") ?: ""
        set(v) = sp.edit().putString("gemini_key", v.trim()).apply()

    var geminiVoice: String
        get() = sp.getString("gemini_voice", "Charon") ?: "Charon"
        set(v) = sp.edit().putString("gemini_voice", v).apply()

    var geminiModel: String
        get() = sp.getString("gemini_model", "gemini-2.5-flash-preview-tts") ?: "gemini-2.5-flash-preview-tts"
        set(v) = sp.edit().putString("gemini_model", v).apply()

    fun phoneVoice(lang: String): String? = sp.getString("phone_voice_$lang", null)
    fun setPhoneVoice(lang: String, name: String?) = sp.edit().putString("phone_voice_$lang", name).apply()

    /** Sender IDs the user trusts in addition to the built-in bank list (e.g. "ABCBNK"). */
    var trustedSenders: Set<String>
        get() = sp.getStringSet("trusted_senders", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("trusted_senders", v).apply()

    /** User's own name(s) as banks print them — transfers to these names are self-transfers. */
    var myNames: String
        get() = sp.getString("my_names", "") ?: ""
        set(v) = sp.edit().putString("my_names", v).apply()

    fun myNameList(): List<String> = myNames.split(',', '\n').map { it.trim() }.filter { it.length >= 3 }

    fun dismissedFraud(): Set<Long> =
        (sp.getStringSet("dismissed_fraud", emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    fun dismissFraud(id: Long) {
        val s = (sp.getStringSet("dismissed_fraud", emptySet()) ?: emptySet()).toMutableSet()
        s += id.toString()
        sp.edit().putStringSet("dismissed_fraud", s).apply()
    }

    // ---- Upcoming store (used by alarms & SMS receiver without a full rescan) ----

    fun saveUpcoming(list: List<UpcomingDebit>) {
        val arr = JSONArray()
        list.forEach { u ->
            arr.put(JSONObject().apply {
                put("key", u.key); put("mk", u.merchant.key); put("mn", u.merchant.name)
                put("mc", u.merchant.color); put("mcat", u.merchant.category)
                put("amt", u.amount); put("due", u.dueDate); put("bn", u.bankName); put("bs", u.bankShort)
                put("bc", u.bankColor); put("src", u.source); put("ca", u.createdAt); put("sms", u.smsBody ?: "")
            })
        }
        sp.edit().putString("upcoming_json", arr.toString()).apply()
    }

    fun loadUpcoming(): List<UpcomingDebit> {
        val raw = sp.getString("upcoming_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                UpcomingDebit(
                    key = o.getString("key"),
                    merchant = MerchantRegistry.fromStored(o.getString("mk"), o.getString("mn"), o.getLong("mc"), o.getString("mcat")),
                    amount = o.getDouble("amt"), dueDate = o.getLong("due"), bankName = o.getString("bn"),
                    bankShort = o.getString("bs"), bankColor = o.getLong("bc"), source = o.getString("src"),
                    createdAt = o.optLong("ca", 0L), smsBody = o.optString("sms").ifBlank { null },
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addUpcoming(item: UpcomingDebit) {
        val list = loadUpcoming().filterNot {
            it.key == item.key || (it.merchant.key == item.merchant.key && kotlin.math.abs(it.dueDate - item.dueDate) < 4L * 86_400_000L)
        } + item
        saveUpcoming(list.sortedBy { it.dueDate })
    }

    fun wasAnnounced(slot: String, key: String): Boolean =
        (sp.getStringSet("announced", emptySet()) ?: emptySet()).contains("$slot|$key")

    fun markAnnounced(slot: String, keys: List<String>) {
        val today = slot.substringBefore('#')
        val s = (sp.getStringSet("announced", emptySet()) ?: emptySet())
            .filter { it.startsWith(today) }.toMutableSet() // prune older days
        keys.forEach { s += "$slot|$it" }
        sp.edit().putStringSet("announced", s).apply()
    }
}
