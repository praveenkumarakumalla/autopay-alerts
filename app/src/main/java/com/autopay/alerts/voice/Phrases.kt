package com.autopay.alerts.voice

import com.autopay.alerts.data.DateParser
import java.time.format.DateTimeFormatter
import java.util.Locale

object Phrases {

    fun amount(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.2f", v)

    private fun whenText(lang: String, dueMs: Long): String {
        val days = DateParser.daysBetween(System.currentTimeMillis(), dueMs)
        val date = DateParser.toLocal(dueMs)
        return when (lang) {
            "te" -> when {
                days <= 0L -> "ఈరోజు"
                days == 1L -> "రేపు"
                days < 7L -> "$days రోజుల్లో"
                else -> date.format(DateTimeFormatter.ofPattern("MMMM d", Locale("te", "IN"))) + " న"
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
        val a = amount(amt)
        return when (lang) {
            "te" -> if (who != null) "మీ $bank ఖాతాలో $who నుండి $a రూపాయలు జమ అయ్యాయి." + (via?.let { " $it ద్వారా." } ?: "")
            else "మీ $bank ఖాతాలో $a రూపాయలు జమ అయ్యాయి."
            "hi" -> if (who != null) "आपके $bank खाते में $who से $a रुपये जमा हुए हैं।" + (via?.let { " $it के ज़रिए।" } ?: "")
            else "आपके $bank खाते में $a रुपये जमा हुए हैं।"
            else -> if (who != null) "You have received $a rupees from $who in your $bank account" + (via?.let { ", via $it." } ?: ".")
            else "$a rupees credited to your $bank account."
        }
    }

    fun debit(lang: String, amt: Double, merchant: String, bank: String): String {
        val a = amount(amt)
        return when (lang) {
            "te" -> "మీ $bank ఖాతా నుండి $merchant కోసం $a రూపాయలు డెబిట్ అయ్యాయి."
            "hi" -> "आपके $bank खाते से $merchant के लिए $a रुपये डेबिट हुए हैं।"
            else -> "$a rupees debited from your $bank account for $merchant."
        }
    }

    fun upcoming(lang: String, merchant: String, amt: Double, dueMs: Long): String {
        val a = amount(amt)
        val w = whenText(lang, dueMs)
        return when (lang) {
            "te" -> "రిమైండర్. $merchant, $a రూపాయలు $w ఆటో డెబిట్ అవుతాయి."
            "hi" -> "रिमाइंडर। $merchant, $a रुपये $w ऑटो डेबिट होंगे।"
            else -> "Reminder. $merchant, $a rupees will be debited $w."
        }
    }

    fun newMandate(lang: String, merchant: String, amt: Double, dueMs: Long): String {
        val a = amount(amt)
        val w = whenText(lang, dueMs)
        return when (lang) {
            "te" -> "కొత్త ఆటో డెబిట్ నమోదైంది. $merchant, $a రూపాయలు, $w డెబిట్ అవుతాయి."
            "hi" -> "नया ऑटो डेबिट दर्ज हुआ है। $merchant, $a रुपये, $w डेबिट होंगे।"
            else -> "New auto debit noted. $merchant, $a rupees will be debited $w."
        }
    }

    fun fraud(lang: String, sender: String): String {
        val s = speakableSender(sender)
        return when (lang) {
            "te" -> "హెచ్చరిక! $s నుండి అనుమానాస్పద మెసేజ్ వచ్చింది. ఎలాంటి లింక్ క్లిక్ చేయకండి, OTP ఎవరికీ చెప్పకండి."
            "hi" -> "सावधान! $s से एक संदिग्ध मैसेज आया है। किसी लिंक पर क्लिक न करें और OTP किसी को न बताएं।"
            else -> "Warning! A suspicious message was received from $s. Do not click any links or share your OTP."
        }
    }

    fun test(lang: String): String = when (lang) {
        "te" -> "ఆటో పే అలర్ట్స్ వాయిస్ పని చేస్తోంది. Netflix, 499 రూపాయలు రేపు ఆటో డెబిట్ అవుతాయి."
        "hi" -> "ऑटो पे अलर्ट्स की आवाज़ काम कर रही है। Netflix, 499 रुपये कल ऑटो डेबिट होंगे।"
        else -> "AutoPay Alerts voice is working. Netflix, 499 rupees will be debited tomorrow."
    }

    private fun speakableSender(sender: String): String {
        val digits = sender.filter { it.isDigit() }
        if (digits.length >= 7 && digits.length == sender.count { it.isLetterOrDigit() }) {
            return "number ending " + digits.takeLast(4).toCharArray().joinToString(" ")
        }
        return sender.split('-').filter { it.isNotBlank() }.maxByOrNull { it.length } ?: sender
    }
}
