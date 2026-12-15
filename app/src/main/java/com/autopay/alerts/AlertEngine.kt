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
        if (!firstSms(ctx, body)) return
        val prefs = Prefs(ctx)
        com.autopay.alerts.data.SmsParser.extraTrusted = prefs.trustedSenders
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
                    if (prefs.voiceCredit && firstAlert(ctx, t)) lines += { lang -> Phrases.credit(lang, t.amount, who, t.bank.short, t.viaApp) }
                } else {
                    Notifier.show(
                        ctx, Notifier.CH_MONEY, nid,
                        "${money(t.amount)} debited · ${t.bank.short}",
                        "${t.merchant.name}" + (t.account?.let { " from $it" } ?: "") + if (t.isAutoPay) " (AutoPay)" else "",
                        0xFFE11D48.toInt(),
                    )
                    if (prefs.voiceDebit && firstAlert(ctx, t)) lines += { lang -> Phrases.debit(lang, t.amount, t.merchant.name, t.bank.short) }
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

        // ---- Low balance / large spend / budget alerts ----
        val mp = com.autopay.alerts.data.MoneyPrefs(ctx)
        val myNames = prefs.myNameList()
        parsed.filterIsInstance<Parsed.Transaction>().map { it.txn }.forEach { t ->
            val isSelf = com.autopay.alerts.data.SelfTransfer.isObviousSelf(t, myNames)
            val bal = t.balance
            if (mp.lowBalanceAlert && bal != null && t.mode != "Credit Card" && bal < mp.lowBalance) {
                Notifier.show(
                    ctx, Notifier.CH_MONEY, 60000 + (t.bank.code.hashCode() and 0xfff),
                    "⚠ Low balance · ${t.bank.short}" + (t.account?.let { " ••" + it.takeLast(4) } ?: ""),
                    "Only ${money(bal)} left. Upcoming auto-debits may bounce.", 0xFFFF9500.toInt(),
                )
                if (prefs.voiceReminder) lines += { lang -> Phrases.lowBalance(lang, t.bank.short, bal) }
            }
            if (mp.largeSpendAlert && t.type == TxnType.DEBIT && !isSelf && t.amount >= mp.largeSpend) {
                Notifier.show(
                    ctx, Notifier.CH_FRAUD, 61000 + (time % 1000).toInt(),
                    "Large spend: ${money(t.amount)} · ${t.merchant.name}",
                    "From ${t.bank.name}" + (t.account?.let { " $it" } ?: "") + ". If this wasn't you, call your bank now.", 0xFFFF3B30.toInt(),
                )
                if (prefs.voiceDebit) lines += { lang -> Phrases.largeSpend(lang, t.amount, t.merchant.name) }
            }
        }
        if (parsed.any { it is Parsed.Transaction && it.txn.type == TxnType.DEBIT }) {
            try { checkBudgets(ctx, mp, prefs, lines) } catch (e: Exception) { Log.w("AlertEngine", "budget", e) }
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

    /** Sends 80% / 100% budget alerts once per month per budget. */
    private fun checkBudgets(ctx: Context, mp: com.autopay.alerts.data.MoneyPrefs, prefs: Prefs, lines: MutableList<(String) -> String>) {
        if (mp.monthlyBudget <= 0 && mp.categoryBudgets().isEmpty()) return
        val r = SmsRepository.scan(ctx, days = 35, includeFraud = false)
        val month = java.time.YearMonth.now().toString()
        com.autopay.alerts.data.MoneyCalc.budgets(r.txns, mp).forEach { b ->
            val pct = (b.fraction * 100).toInt()
            val level = when { pct >= 100 -> 100; pct >= 80 -> 80; else -> return@forEach }
            val key = "$month|${b.label}|$level"
            if (mp.budgetAlertSent(key)) return@forEach
            mp.markBudgetAlert(key)
            Notifier.show(
                ctx, Notifier.CH_REMINDER, 62000 + (b.label.hashCode() and 0xfff),
                (if (b.label == "Total") "Monthly budget" else "${b.label} budget") + if (level >= 100) " exceeded" else " $pct% used",
                "Spent ${money(b.spent)} of ${money(b.budget)} this month.",
                if (level >= 100) 0xFFFF3B30.toInt() else 0xFFFF9500.toInt(),
            )
            if (prefs.voiceReminder) lines += { lang -> Phrases.budget(lang, b.label, pct, b.spent, b.budget) }
        }
    }

    /**
     * The same payment can arrive twice: as a UPI-app notification and as a bank SMS.
     * Returns true only the first time (same type + amount within 10 minutes).
     */
    /** Same SMS may arrive via the SMS broadcast and via the Messages app notification: handle once. */
    @Synchronized
    fun firstSms(ctx: Context, body: String): Boolean {
        val sp = ctx.getSharedPreferences("autopay_recent_alerts", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val key = body.filter { it.isLetterOrDigit() }.take(120).hashCode().toString()
        val live = (sp.getStringSet("sms", emptySet()) ?: emptySet())
            .filter { (it.substringAfter('|').toLongOrNull() ?: 0L) > now - 15 * 60_000L }.toMutableSet()
        val seen = live.any { it.substringBefore('|') == key }
        live += "$key|$now"
        sp.edit().putStringSet("sms", live).apply()
        return !seen
    }

    @Synchronized
    fun firstAlert(ctx: Context, t: com.autopay.alerts.data.Txn): Boolean {
        val sp = ctx.getSharedPreferences("autopay_recent_alerts", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val key = t.type.name + "|" + Math.round(t.amount * 100)
        val live = (sp.getStringSet("r", emptySet()) ?: emptySet())
            .filter { (it.substringAfterLast('|').toLongOrNull() ?: 0L) > now - 10 * 60_000L }.toMutableSet()
        val seen = live.any { it.substringBeforeLast('|') == key }
        live += "$key|$now"
        sp.edit().putStringSet("r", live).apply()
        return !seen
    }

    /** A payment seen in a UPI / bank app notification (covers ₹500-and-below payments without SMS). */
    suspend fun onUpiPayment(ctx: Context, t: com.autopay.alerts.data.Txn) {
        if (!com.autopay.alerts.data.NotifStore(ctx).add(t)) return
        val prefs = Prefs(ctx)
        val mp = com.autopay.alerts.data.MoneyPrefs(ctx)
        val lines = ArrayList<(String) -> String>()
        val isSelf = com.autopay.alerts.data.SelfTransfer.isObviousSelf(t, prefs.myNameList())
        if (firstAlert(ctx, t)) {
            if (t.type == TxnType.CREDIT && prefs.voiceCredit) lines += { lang -> Phrases.upiCredit(lang, t.amount, t.counterparty, t.viaApp ?: "UPI") }
            if (t.type == TxnType.DEBIT && prefs.voiceDebit) lines += { lang -> Phrases.upiDebit(lang, t.amount, t.merchant.name, t.viaApp ?: "UPI") }
        }
        if (mp.largeSpendAlert && t.type == TxnType.DEBIT && !isSelf && t.amount >= mp.largeSpend) {
            Notifier.show(
                ctx, Notifier.CH_FRAUD, 61000 + (t.date % 1000).toInt(),
                "Large spend: ${money(t.amount)} · ${t.merchant.name}",
                "Paid via ${t.viaApp}. If this wasn't you, contact your bank now.", 0xFFFF3B30.toInt(),
            )
        }
        if (t.type == TxnType.DEBIT && !isSelf) {
            try { checkBudgets(ctx, mp, prefs, lines) } catch (e: Exception) { Log.w("AlertEngine", "budget", e) }
        }
        if (prefs.voiceEnabled && lines.isNotEmpty()) VoiceAnnouncer.speak(ctx) { lang -> lines.map { it(lang) } }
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

        notifyUpcoming(ctx, due)
        if (prefs.voiceEnabled && prefs.voiceReminder) {
            VoiceAnnouncer.speak(ctx) { lang -> due.map { Phrases.upcoming(lang, it.merchant.name, it.amount, it.dueDate) } }
        }
        prefs.markAnnounced(slot, due.map { it.key })
    }

    /** One notification per upcoming auto-debit, with the real app logo when installed. */
    fun notifyUpcoming(ctx: Context, items: List<com.autopay.alerts.data.UpcomingDebit>) {
        val now = System.currentTimeMillis()
        items.forEach { u ->
            val d = DateParser.daysBetween(now, u.dueDate)
            val whenTxt = when (d) { 0L -> "TODAY"; 1L -> "TOMORROW"; else -> "in $d days" }
            val icon = try {
                com.autopay.alerts.ui.AppIcons.loadBitmap(ctx, u.merchant.name)
            } catch (_: Exception) { null }
            Notifier.show(
                ctx, Notifier.CH_REMINDER, 30000 + (u.key.hashCode() and 0x3fff),
                "⏰ ${u.merchant.name} · ${money(u.amount)} auto-debit $whenTxt",
                "${money(u.amount)} will be debited from your ${u.bankName} account on ${com.autopay.alerts.ui.Fmt.dayShort(u.dueDate)}. " +
                    "Keep enough balance to avoid bounce charges.",
                u.merchant.color.toInt(), icon,
            )
        }
    }

    /**
     * Called after every scan (app open / refresh): makes sure the "1 day before" notification
     * is shown even if the phone missed the 9 AM alarm. Once per day per debit, no voice.
     */
    fun notifyDueSoonOnce(ctx: Context, upcoming: List<com.autopay.alerts.data.UpcomingDebit>) {
        val prefs = Prefs(ctx)
        val slot = LocalDate.now().toString() + "#n"
        val now = System.currentTimeMillis()
        val due = upcoming.filter { DateParser.daysBetween(now, it.dueDate) in 0L..1L }
            .filterNot { prefs.wasAnnounced(slot, it.key) }
        if (due.isEmpty()) return
        notifyUpcoming(ctx, due)
        prefs.markAnnounced(slot, due.map { it.key })
    }

    fun currentSlot(): String {
        val today = LocalDate.now().toString()
        return if (LocalTime.now().hour < 14) "$today#am" else "$today#pm"
    }
}
