package com.autopay.alerts.voice

import com.autopay.alerts.data.DateParser
import java.time.format.DateTimeFormatter
import java.util.Locale

object Phrases {

    /** Plain number for notifications. */
    fun amount(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.2f", v)

    private fun a(lang: String, v: Double) = Pron.amount(lang, v)
    private fun n(lang: String, s: String) = Pron.name(lang, s)

    private val teMonths = arrayOf("జనవరి", "ఫిబ్రవరి", "మార్చి", "ఏప్రిల్", "మే", "జూన్", "జూలై", "ఆగస్టు", "సెప్టెంబర్", "అక్టోబర్", "నవంబర్", "డిసెంబర్")

    private fun whenText(lang: String, dueMs: Long): String {
        val days = DateParser.daysBetween(System.currentTimeMillis(), dueMs)
        val date = DateParser.toLocal(dueMs)
        return when (lang) {
            "te" -> when {
                days <= 0L -> "ఈరోజు"
                days == 1L -> "రేపు"
                days < 7L -> "$days రోజుల్లో"
                else -> "${teMonths[date.monthValue - 1]} ${date.dayOfMonth} న"
            }
            "hi" -> when {
                days <= 0L -> "आज"
                days == 1L -> "कल"
                days < 7L -> "$days दिन में"
                else -> date.format(DateTimeFormatter.ofPattern("d MMMM", Locale("hi", "IN"))) + " को"
            }
            else -> when {
                days <= 0L -> "today"
                days == 1L -> "tomorrow"
                days < 7L -> "in $days days"
                else -> "on " + date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))
            }
        }
    }

    fun credit(lang: String, amt: Double, who: String?, bank: String, via: String?): String {
        val b = n(lang, bank); val w = who?.let { n(lang, it) }; val v = via?.let { n(lang, it) }; val am = a(lang, amt)
        return when (lang) {
            "te" -> if (w != null) "మీ $b ఖాతాలో, $w నుండి, $am జమ అయ్యాయి." + (v?.let { " $it ద్వారా." } ?: "")
            else "మీ $b ఖాతాలో $am జమ అయ్యాయి."
            "hi" -> if (w != null) "आपके $b खाते में, $w से, $am जमा हुए हैं।" + (v?.let { " $it के ज़रिए।" } ?: "")
            else "आपके $b खाते में $am जमा हुए हैं।"
            else -> if (w != null) "You have received $am from $w, in your $b account" + (v?.let { ", via $it." } ?: ".")
            else "$am credited to your $b account."
        }
    }

    fun debit(lang: String, amt: Double, merchant: String, bank: String): String {
        val b = n(lang, bank); val m = n(lang, merchant); val am = a(lang, amt)
        return when (lang) {
            "te" -> "మీ $b ఖాతా నుండి, $m కోసం, $am డెబిట్ అయ్యాయి."
            "hi" -> "आपके $b खाते से, $m के लिए, $am डेबिट हुए हैं।"
            else -> "$am debited from your $b account, for $m."
        }
    }

    fun upcoming(lang: String, merchant: String, amt: Double, dueMs: Long): String {
        val m = n(lang, merchant); val am = a(lang, amt); val w = whenText(lang, dueMs)
        return when (lang) {
            "te" -> "రిమైండర్. $m, $am, $w ఆటో డెబిట్ అవుతాయి."
            "hi" -> "रिमाइंडर। $m, $am, $w ऑटो डेबिट होंगे।"
            else -> "Reminder. $m, $am will be debited $w."
        }
    }

    fun newMandate(lang: String, merchant: String, amt: Double, dueMs: Long): String {
        val m = n(lang, merchant); val am = a(lang, amt); val w = whenText(lang, dueMs)
        return when (lang) {
            "te" -> "కొత్త ఆటో డెబిట్ నమోదైంది. $m, $am, $w డెబిట్ అవుతాయి."
            "hi" -> "नया ऑटो डेबिट दर्ज हुआ है। $m, $am, $w डेबिट होंगे।"
            else -> "New auto debit noted. $m, $am will be debited $w."
        }
    }

    fun fraud(lang: String, sender: String): String {
        val s = speakableSender(lang, sender)
        return when (lang) {
            "te" -> "హెచ్చరిక! $s నుండి అనుమానాస్పద మెసేజ్ వచ్చింది. ఎలాంటి లింక్ క్లిక్ చేయకండి. ఓ టి పి ఎవరికీ చెప్పకండి."
            "hi" -> "सावधान! $s से एक संदिग्ध मैसेज आया है। किसी लिंक पर क्लिक न करें, और ओ टी पी किसी को न बताएं।"
            else -> "Warning! A suspicious message was received from $s. Do not click any links, or share your O T P."
        }
    }

    fun upiCredit(lang: String, amt: Double, who: String?, app: String): String {
        val am = a(lang, amt); val ap = n(lang, app); val w = who?.let { n(lang, it) }
        return when (lang) {
            "te" -> "$ap ద్వారా" + (w?.let { " $it నుండి" } ?: "") + " $am వచ్చాయి."
            "hi" -> "$ap से" + (w?.let { " $it ने" } ?: "") + " $am भेजे हैं।"
            else -> "You received $am" + (w?.let { " from $it" } ?: "") + ", via $ap."
        }
    }

    fun upiDebit(lang: String, amt: Double, to: String, app: String): String {
        val am = a(lang, amt); val ap = n(lang, app); val t = n(lang, to)
        return when (lang) {
            "te" -> "$ap ద్వారా $t కి $am పంపారు."
            "hi" -> "$ap से $t को $am भेजे गए।"
            else -> "$am paid to $t, via $ap."
        }
    }

    fun lowBalance(lang: String, bank: String, bal: Double): String {
        val b = n(lang, bank); val am = a(lang, bal)
        return when (lang) {
            "te" -> "జాగ్రత్త. మీ $b ఖాతాలో బ్యాలెన్స్ $am మాత్రమే ఉంది."
            "hi" -> "सावधान। आपके $b खाते में सिर्फ़ $am बचे हैं।"
            else -> "Heads up. Your $b account balance is low, only $am left."
        }
    }

    fun largeSpend(lang: String, amt: Double, merchant: String): String {
        val m = n(lang, merchant); val am = a(lang, amt)
        return when (lang) {
            "te" -> "పెద్ద మొత్తం ఖర్చు. $m కి $am డెబిట్ అయ్యాయి. ఇది మీరు చేసిందేనా చెక్ చేసుకోండి."
            "hi" -> "बड़ा खर्च। $m के लिए $am डेबिट हुए हैं। कृपया जाँच लें कि यह आपने किया है।"
            else -> "Large spend alert. $am debited for $m. Please check this was you."
        }
    }

    fun budget(lang: String, label: String, pct: Int, spent: Double, budget: Double): String {
        val sp = a(lang, spent); val bu = a(lang, budget)
        val isTotal = label == "Total"
        return when (lang) {
            "te" -> (if (isTotal) "ఈ నెల బడ్జెట్" else "$label బడ్జెట్") +
                (if (pct >= 100) " దాటిపోయింది. " else " లో $pct శాతం ఖర్చైంది. ") + "ఇప్పటివరకు $sp, బడ్జెట్ $bu."
            "hi" -> (if (isTotal) "इस महीने का बजट" else "$label बजट") +
                (if (pct >= 100) " पार हो गया है। " else " का $pct प्रतिशत खर्च हो गया है। ") + "अब तक $sp, बजट $bu."
            else -> (if (isTotal) "Monthly budget" else "$label budget") +
                (if (pct >= 100) " exceeded. " else " is $pct percent used. ") + "You have spent $sp of $bu."
        }
    }

    fun test(lang: String): String = when (lang) {
        "te" -> "నమస్కారం. ఆటో పే అలర్ట్స్ వాయిస్ పని చేస్తోంది. నెట్‌ఫ్లిక్స్, 499 రూపాయలు, రేపు ఆటో డెబిట్ అవుతాయి."
        "hi" -> "नमस्ते। ऑटो पे अलर्ट्स की आवाज़ काम कर रही है। नेटफ्लिक्स, 499 रुपये, कल ऑटो डेबिट होंगे।"
        else -> "Hello. AutoPay Alerts voice is working. Netflix, four hundred ninety nine rupees will be debited tomorrow."
    }

    private fun speakableSender(lang: String, sender: String): String {
        val digits = sender.filter { it.isDigit() }
        if (digits.length >= 7 && digits.length == sender.count { it.isLetterOrDigit() }) {
            val last = digits.takeLast(4).toCharArray().joinToString(" ")
            return when (lang) { "te" -> "$last తో ముగిసే నంబర్"; "hi" -> "$last पर ख़त्म होने वाले नंबर"; else -> "a number ending $last" }
        }
        val token = sender.split('-').filter { it.isNotBlank() }.maxByOrNull { it.length } ?: sender
        return token.toCharArray().joinToString(" ")
    }
}
