package com.autopay.alerts.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** RBI-licensed credit bureaus. Each must give 1 free full credit report + score per calendar year. */
data class Bureau(
    val code: String,
    val name: String,
    val short: String,
    val color: Long,
    val freeReportUrl: String,
    val note: String,
)

object Bureaus {
    val all = listOf(
        Bureau("CIBIL", "TransUnion CIBIL", "CIBIL", 0xFF00A6CA, "https://www.cibil.com/freecibilscore",
            "Most used by banks for loans & credit cards"),
        Bureau("EXPERIAN", "Experian India", "Experian", 0xFF1D4F91, "https://www.experian.in/",
            "Detailed 36-month repayment history"),
        Bureau("EQUIFAX", "Equifax India", "Equifax", 0xFFC8102E, "https://www.equifax.co.in/",
            "Free full report once every calendar year"),
        Bureau("CRIF", "CRIF High Mark", "CRIF", 0xFF0B7A3E, "https://www.crifhighmark.com/",
            "Strong for MFI, rural & small loans"),
    )
    fun byCode(c: String) = all.firstOrNull { it.code == c }
}

data class ScoreEntry(val bureau: String, val score: Int, val date: Long)

/** SMS-derived signals that affect credit score. */
data class CreditHealth(
    val creditCards: List<String> = emptyList(),
    val lateFeeMsgs: Int = 0,
    val bounceMsgs: Int = 0,
    val overdueMsgs: Int = 0,
    val loanEnquiries: Int = 0,
    val emiCount90d: Int = 0,
    val emiAmount90d: Double = 0.0,
    val cardBillsDue: Int = 0,
    val recentFlags: List<Pair<Long, String>> = emptyList(),
)

object CreditSignals {
    private val lateFee = Regex("""(?i)(late (payment )?fee|late charge|penal (interest|charge)|delayed payment charge)""")
    private val bounce = Regex("""(?i)(bounce|bounced|dishonou?r|returned unpaid|nach.{0,30}(return|fail|reject)|ecs.{0,30}(return|fail)|insufficient (funds|balance))""")
    private val overdueRx = Regex("""(?i)(overdue|past due|is due since|remains unpaid|payment pending since|dpd)""")
    private val enquiry = Regex("""(?i)(loan application|credit card application|application (no|number|id)).{0,60}(received|submitted|under process|approved|sanctioned)""")
    private val emi = Regex("""(?i)\bemi\b""")
    private val cardDue = Regex("""(?i)(total (amount )?due|min(imum)? (amount )?due).{0,80}(due (date|on|by))""")

    class Acc {
        val cards = LinkedHashSet<String>()
        var late = 0; var bounces = 0; var overdue = 0; var enq = 0; var emiN = 0; var emiAmt = 0.0; var due = 0
        val flags = ArrayList<Pair<Long, String>>()

        fun add(sender: String, body: String, date: Long, now: Long, txn: Txn?) {
            val n = body.lowercase()
            if (txn != null && txn.mode == "Credit Card") cards += txn.bank.short + " " + (txn.account ?: "card")
            if (lateFee.containsMatchIn(body)) { late++; if (flags.size < 8) flags += date to "Late fee charged" }
            if (bounce.containsMatchIn(body)) { bounces++; if (flags.size < 8) flags += date to "Payment bounced / NACH returned" }
            if (overdueRx.containsMatchIn(body) && !n.contains("avoid")) { overdue++; if (flags.size < 8) flags += date to "Overdue reminder" }
            if (enquiry.containsMatchIn(body)) enq++
            if (txn != null && txn.type == TxnType.DEBIT && emi.containsMatchIn(n) && now - date < 90L * 86_400_000L) { emiN++; emiAmt += txn.amount }
            if (cardDue.containsMatchIn(body) && now - date < 35L * 86_400_000L) due++
        }

        fun build() = CreditHealth(cards.toList(), late, bounces, overdue, enq, emiN, emiAmt, due, flags.sortedByDescending { it.first })
    }
}

class ScoreStore(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("autopay_credit", Context.MODE_PRIVATE)

    fun load(): List<ScoreEntry> = try {
        val a = JSONArray(sp.getString("scores", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { ScoreEntry(it.getString("b"), it.getInt("s"), it.getLong("d")) }
            .sortedBy { it.date }
    } catch (e: Exception) { emptyList() }

    fun add(e: ScoreEntry) {
        val a = JSONArray()
        (load() + e).takeLast(60).forEach { a.put(JSONObject().put("b", it.bureau).put("s", it.score).put("d", it.date)) }
        sp.edit().putString("scores", a.toString()).apply()
    }

    fun remove(e: ScoreEntry) {
        val a = JSONArray()
        load().filterNot { it == e }.forEach { a.put(JSONObject().put("b", it.bureau).put("s", it.score).put("d", it.date)) }
        sp.edit().putString("scores", a.toString()).apply()
    }

    fun lastOpened(bureau: String): Long = sp.getLong("opened_$bureau", 0L)
    fun markOpened(bureau: String) = sp.edit().putLong("opened_$bureau", System.currentTimeMillis()).apply()
}

/**
 * Plug-in point for a paid bureau / aggregator API (e.g. via your own backend server).
 * The free build uses [OfficialBureauProvider], which opens each bureau's own free-report page.
 * To add a paid provider: implement [ApiCreditProvider.fetch] against YOUR backend (never put
 * aggregator API keys inside the APK), add the INTERNET permission, and set [CreditProviders.api].
 */
interface CreditProvider {
    val id: String
    val needsInternet: Boolean
}

object OfficialBureauProvider : CreditProvider {
    override val id = "official"
    override val needsInternet = false // opens bureau site in the browser
}

data class CreditFetchRequest(val fullName: String, val mobile: String, val pan: String, val consentText: String, val consentAt: Long)
data class CreditFetchResult(val bureau: String, val score: Int?, val error: String?)

interface ApiCreditProvider : CreditProvider {
    suspend fun fetch(req: CreditFetchRequest): CreditFetchResult
}

object CreditProviders {
    /** null in the free build. Set to your backend-backed implementation to enable in-app fetch. */
    val api: ApiCreditProvider? = null
}
