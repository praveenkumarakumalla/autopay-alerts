package com.autopay.alerts

import android.content.Context
import android.util.Log
import com.autopay.alerts.data.DateParser
import com.autopay.alerts.data.FraudDetector
import com.autopay.alerts.data.Parsed
import com.autopay.alerts.data.Prefs
import com.autopay.alerts.data.SmsRepository
import com.autopay.alerts.data.TxnType
import com.autopay.alerts.voice.Phrases
import com.autopay.alerts.voice.VoiceAnnouncer
import java.time.LocalDate
import java.time.LocalTime

/** Handles a freshly received SMS and the daily reminder check. */
object AlertEngine {

    private fun money(v: Double) = "₹" + Phrases.amount(v)

    suspend fun onSmsReceived(ctx: Context, sender: String, body: String, time: Long) {
        val prefs = Prefs(ctx)
        val lines = ArrayList<(String) -> String>()
        val parsed = try { SmsParser_parse(sender, body, time) } catch (e: Exception) { Log.e("AlertEngine", "parse", e); emptyList() }

        for (p in parsed) when (p) {
            is Parsed.Transaction -> {
                val t = p.txn
                val nid = (time % 100000).toInt() + 1000
                if (t.type == TxnType.CREDIT) {
                    val who = t.counterparty
                    Notifier.show(
                        ctx, Notifier.CH_MONEY, nid,
                        "${money(t.amount)} received · ${t.bank.short}",
                        (who?.let { "From $it" } ?: "Credited") + (t.account?.let { " to $it" } ?: "") + (t.viaApp?.let { " via $it" } ?: ""),
                        0xFF16A34A.toInt(),
                    )
                    if (prefs.voiceCredit) lines += { lang -> Phrases.credit(lang, t.amount, who, t.bank.short, t.viaApp) }
                } else {
                    Notifier.show(
                        ctx, Notifier.CH_MONEY, nid,
                        "${money(t.amount)} debited · ${t.bank.short}",
                        "${t.merchant.name}" + (t.account?.let { " from $it" } ?: "") + if (t.isAutoPay) " (AutoPay)" else "",
                        0xFFE11D48.toInt(),
                    )
                    if (prefs.voiceDebit) lines += { lang -> Phrases.debit(lang, t.amount, t.merchant.name, t.bank.short) }
                }
            }
            is Parsed.Upcoming -> {
                val u = p.item
                prefs.addUpcoming(u)
                val days = DateParser.daysBetween(System.currentTimeMillis(), u.dueDate)
                Notifier.show(
                    ctx, Notifier.CH_REMINDER, (u.key.hashCode() and 0xffff) + 20000,
                    "Upcoming auto-debit: ${u.merchant.name}",
                    "${money(u.amount)} from ${u.bankShort} " + when {
                        days <= 0 -> "today"
                        days == 1L -> "tomorrow"
                        else -> "in $days days"
                    },
                )
                if (prefs.voiceReminder) lines += { lang -> Phrases.newMandate(lang, u.merchant.name, u.amount, u.dueDate) }
            }
        }

        val fraud = FraudDetector.analyze(time, sender, body, time)
        if (fraud != null && fraud.level != "LOW") {
            Notifier.show(
                ctx, Notifier.CH_FRAUD, (time % 100000).toInt() + 50000,
                "⚠ Possible fraud SMS from $sender",
                fraud.reasons.joinToString(" • ") + ". Do not click links or share OTP.",
                0xFFF59E0B.toInt(),
            )
            if (prefs.voiceFraud) lines += { lang -> Phrases.fraud(lang, sender) }
        }

        if (prefs.voiceEnabled && lines.isNotEmpty()) {
            VoiceAnnouncer.speak(ctx) { lang -> lines.map { it(lang) } }
        }
    }

    private fun SmsParser_parse(sender: String, body: String, time: Long) =
        com.autopay.alerts.data.SmsParser.parse(time, sender, body, time)

    /** Called by the alarm: announce auto-debits due today, tomorrow or in 2 days. */
    suspend fun dailyCheck(ctx: Context, slot: String) {
        val prefs = Prefs(ctx)
        val list = if (SmsRepository.hasSmsPermission(ctx)) {
            val r = SmsRepository.scan(ctx, days = 200, includeFraud = false)
            prefs.saveUpcoming(r.upcoming)
            r.upcoming
        } else prefs.loadUpcoming()

        val now = System.currentTimeMillis()
        val due = list.filter { DateParser.daysBetween(now, it.dueDate) in 0L..2L }
            .filterNot { prefs.wasAnnounced(slot, it.key) }
        if (due.isEmpty()) return

        val title = if (due.size == 1) "Auto-debit coming up: ${due[0].merchant.name}" else "${due.size} auto-debits coming up"
        val text = due.joinToString("\n") { u ->
            val d = DateParser.daysBetween(now, u.dueDate)
            "${u.merchant.name} · ${money(u.amount)} · " + when (d) { 0L -> "today"; 1L -> "tomorrow"; else -> "in $d days" } + " (${u.bankShort})"
        }
        Notifier.show(ctx, Notifier.CH_REMINDER, 7001, title, text)

        if (prefs.voiceEnabled && prefs.voiceReminder) {
            VoiceAnnouncer.speak(ctx) { lang -> due.map { Phrases.upcoming(lang, it.merchant.name, it.amount, it.dueDate) } }
        }
        prefs.markAnnounced(slot, due.map { it.key })
    }

    fun currentSlot(): String {
        val today = LocalDate.now().toString()
        return if (LocalTime.now().hour < 14) "$today#am" else "$today#pm"
    }
}
