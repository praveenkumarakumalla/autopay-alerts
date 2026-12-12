package com.autopay.alerts.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import kotlin.math.abs

object SmsRepository {

    private const val DAY = 86_400_000L

    fun hasSmsPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun scan(
        ctx: Context,
        days: Int = 400,
        includeFraud: Boolean = true,
        maxMessages: Int = 25_000,
        onProgress: ((ScanProgress) -> Unit)? = null,
    ): ScanResult {
        if (!hasSmsPermission(ctx)) return ScanResult.EMPTY
        val now = System.currentTimeMillis()
        val since = now - days * DAY
        val fraudSince = now - 120 * DAY
        val dismissed = Prefs(ctx).dismissedFraud()

        val txns = ArrayList<Txn>()
        val explicit = ArrayList<UpcomingDebit>()
        val fraud = ArrayList<FraudAlert>()
        var total = 0
        var bankCount = 0
        val creditAcc = CreditSignals.Acc()
        SmsParser.extraTrusted = Prefs(ctx).trustedSenders
        val ignored = HashMap<String, Int>()

        try {
            ctx.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
                "${Telephony.Sms.DATE} >= ?",
                arrayOf(since.toString()),
                "${Telephony.Sms.DATE} DESC",
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(Telephony.Sms._ID)
                val iAddr = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val iBody = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val iDate = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val count = minOf(c.count, maxMessages)
                val bankSet = LinkedHashSet<String>()
                val bankCodes = LinkedHashMap<String, Long>()
                var fraudCount = 0
                while (c.moveToNext() && total < maxMessages) {
                    total++
                    val id = c.getLong(iId)
                    val sender = c.getString(iAddr) ?: ""
                    val body = c.getString(iBody) ?: ""
                    val date = c.getLong(iDate)
                    try {
                        val parsed = SmsParser.parse(id, sender, body, date)
                        if (parsed.isEmpty() && SmsParser.looksLikeBankAlert(sender, body)) {
                            val tok = BankRegistry.senderToken(sender).filter { it.isLetterOrDigit() }
                            if (tok.length >= 4) ignored[tok] = (ignored[tok] ?: 0) + 1
                        }
                        val isBank = parsed.isNotEmpty() || SmsParser.isBankMessage(sender, body)
                        if (isBank) {
                            bankCount++
                            creditAcc.add(sender, body, date, now, (parsed.firstOrNull { it is Parsed.Transaction } as? Parsed.Transaction)?.txn)
                        }
                        for (p in parsed) when (p) {
                            is Parsed.Transaction -> { txns += p.txn; bankSet += p.txn.bank.short; bankCodes.putIfAbsent(p.txn.bank.code, p.txn.bank.color) }
                            is Parsed.Upcoming -> explicit += p.item
                        }
                        if (includeFraud && date >= fraudSince && id !in dismissed) {
                            FraudDetector.analyze(id, sender, body, date)?.let { fraud += it; fraudCount++ }
                        }
                        if (onProgress != null && (total % 25 == 0 || total == count)) {
                            onProgress(
                                ScanProgress(
                                    scanned = total, total = count, bankSms = bankCount, txns = txns.size,
                                    autoDebits = explicit.size + txns.count { it.isAutoPay }, fraud = fraudCount,
                                    banks = bankSet.toList(), lastSender = sender, lastPreview = body.take(70),
                                    bankCodes = bankCodes.entries.map { it.key to it.value },
                                )
                            )
                        }
                    } catch (e: Exception) {
                        Log.w("SmsRepository", "parse failed for $id", e)
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.w("SmsRepository", "SMS permission missing", e)
        } catch (e: Exception) {
            Log.e("SmsRepository", "scan failed", e)
        }

        // Merge UPI-app payments (needed for ₹500-and-below payments banks may not SMS from Jan 2027).
        // If the bank also sent an SMS for the same payment, keep the SMS (it has account & balance).
        val smsTxns = dedupe(txns)
        val upi = try { NotifStore(ctx).load().filter { it.date >= since } } catch (e: Exception) { emptyList() }
        val extra = upi.filter { n ->
            smsTxns.none { s -> s.type == n.type && abs(s.amount - n.amount) < 0.01 && abs(s.date - n.date) < 15 * 60_000L }
        }
        val deduped = SelfTransfer.mark((smsTxns + extra).sortedByDescending { it.date }, Prefs(ctx).myNameList())
        val upcoming = UpcomingBuilder.build(deduped, explicit, now)
        return ScanResult(
            total, bankCount, deduped, upcoming, fraud, now, creditAcc.build(),
            ignored.entries.sortedByDescending { it.value }.take(15).map { it.key to it.value },
        )
    }

    /** Banks often send the same alert twice (e.g. UPI + account alert). */
    private fun dedupe(list: List<Txn>): List<Txn> {
        val sorted = list.sortedByDescending { it.date }
        val out = ArrayList<Txn>(sorted.size)
        for (t in sorted) {
            val dup = out.asReversed().take(12).any {
                it.type == t.type && abs(it.amount - t.amount) < 0.01 && it.bank.code == t.bank.code &&
                    abs(it.date - t.date) < 3 * 60_000L
            }
            if (!dup) out += t
        }
        return out
    }
}

data class ScanProgress(
    val scanned: Int = 0,
    val total: Int = 0,
    val bankSms: Int = 0,
    val txns: Int = 0,
    val autoDebits: Int = 0,
    val fraud: Int = 0,
    val banks: List<String> = emptyList(),
    val lastSender: String = "",
    val lastPreview: String = "",
    val bankCodes: List<Pair<String, Long>> = emptyList(),
    val done: Boolean = false,
)

object UpcomingBuilder {
    private const val DAY = 86_400_000L

    fun build(txns: List<Txn>, explicit: List<UpcomingDebit>, now: Long): List<UpcomingDebit> {
        val today = DateParser.startOfDay(now)
        val result = ArrayList<UpcomingDebit>()

        // 1. Explicit pre-debit / mandate messages with a future date
        explicit.filter { it.dueDate >= today }
            .sortedByDescending { it.createdAt }
            .forEach { u ->
                val paid = txns.any {
                    it.type == TxnType.DEBIT && it.merchant.key == u.merchant.key && abs(it.amount - u.amount) < 1.0 &&
                        it.date > u.createdAt && it.date >= u.dueDate - 3 * DAY
                }
                val dup = result.any { it.merchant.key == u.merchant.key && abs(it.dueDate - u.dueDate) <= 3 * DAY }
                if (!paid && !dup) result += u
            }

        // 2. Predicted from past recurring auto-debits
        val todayLd = DateParser.toLocal(now)
        txns.filter { it.type == TxnType.DEBIT && it.isAutoPay && it.merchant.key != "payment" }
            .groupBy { it.merchant.key }
            .forEach { (_, list) ->
                val sorted = list.sortedBy { it.date }
                val last = sorted.last()
                val gaps = sorted.zipWithNext { a, b -> DateParser.daysBetween(a.date, b.date) }.filter { it >= 5 }.sorted()
                val median = if (gaps.isEmpty()) 30L else gaps[gaps.size / 2]
                val (label, step) = when (median) {
                    in 5L..10L -> "weekly" to { d: java.time.LocalDate -> d.plusWeeks(1) }
                    in 11L..20L -> "fortnightly" to { d: java.time.LocalDate -> d.plusWeeks(2) }
                    in 75L..110L -> "quarterly" to { d: java.time.LocalDate -> d.plusMonths(3) }
                    in 160L..210L -> "half-yearly" to { d: java.time.LocalDate -> d.plusMonths(6) }
                    in 330L..400L -> "yearly" to { d: java.time.LocalDate -> d.plusYears(1) }
                    else -> "monthly" to { d: java.time.LocalDate -> d.plusMonths(1) }
                }
                val periodDays = when (label) {
                    "weekly" -> 7L; "fortnightly" -> 14L; "quarterly" -> 91L; "half-yearly" -> 182L; "yearly" -> 365L; else -> 30L
                }
                val lastLd = DateParser.toLocal(last.date)
                if (java.time.temporal.ChronoUnit.DAYS.between(lastLd, todayLd) > periodDays * 2 + 5) return@forEach
                var next = step(lastLd)
                var guard = 0
                while (next.isBefore(todayLd) && guard++ < 60) next = step(next)
                val nextMs = DateParser.toMs(next)
                if (nextMs - today > 45 * DAY) return@forEach
                if (result.any { it.merchant.key == last.merchant.key && abs(it.dueDate - nextMs) <= 5 * DAY }) return@forEach
                result += UpcomingDebit(
                    key = "p_${last.merchant.key}_${next}",
                    merchant = last.merchant, amount = last.amount, dueDate = nextMs,
                    bankName = last.bank.name, bankShort = last.bank.short, bankColor = last.bank.color,
                    source = "Predicted ($label)", createdAt = last.date, smsBody = last.body,
                )
            }
        return result.sortedBy { it.dueDate }
    }
}
