package com.autopay.alerts.data

import android.content.Context
import org.json.JSONObject
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Budgets, alert thresholds and privacy settings. */
class MoneyPrefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("autopay_money", Context.MODE_PRIVATE)

    var monthlyBudget: Double
        get() = sp.getFloat("monthly_budget", 0f).toDouble()
        set(v) = sp.edit().putFloat("monthly_budget", v.toFloat()).apply()

    fun categoryBudgets(): Map<String, Double> = try {
        val o = JSONObject(sp.getString("cat_budgets", "{}") ?: "{}")
        o.keys().asSequence().associateWith { o.getDouble(it) }.filterValues { it > 0 }
    } catch (e: Exception) { emptyMap() }

    fun setCategoryBudget(cat: String, v: Double) {
        val o = try { JSONObject(sp.getString("cat_budgets", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        if (v > 0) o.put(cat, v) else o.remove(cat)
        sp.edit().putString("cat_budgets", o.toString()).apply()
    }

    var lowBalanceAlert: Boolean
        get() = sp.getBoolean("low_bal_on", true)
        set(v) = sp.edit().putBoolean("low_bal_on", v).apply()

    var lowBalance: Double
        get() = sp.getFloat("low_bal", 1000f).toDouble()
        set(v) = sp.edit().putFloat("low_bal", v.toFloat()).apply()

    var largeSpendAlert: Boolean
        get() = sp.getBoolean("large_on", true)
        set(v) = sp.edit().putBoolean("large_on", v).apply()

    var largeSpend: Double
        get() = sp.getFloat("large", 10000f).toDouble()
        set(v) = sp.edit().putFloat("large", v.toFloat()).apply()

    var hideAmounts: Boolean
        get() = sp.getBoolean("hide_amounts", false)
        set(v) = sp.edit().putBoolean("hide_amounts", v).apply()

    var appLock: Boolean
        get() = sp.getBoolean("app_lock", false)
        set(v) = sp.edit().putBoolean("app_lock", v).apply()

    /** Remember which budget alerts (e.g. "2026-12|ALL|80") were already sent this month. */
    fun budgetAlertSent(key: String) = sp.getStringSet("budget_alerts", emptySet())?.contains(key) == true
    fun markBudgetAlert(key: String) {
        val month = key.substringBefore('|')
        val s = (sp.getStringSet("budget_alerts", emptySet()) ?: emptySet()).filter { it.startsWith(month) }.toMutableSet()
        s += key
        sp.edit().putStringSet("budget_alerts", s).apply()
    }
}

data class AccountBalance(val bank: Bank, val account: String?, val balance: Double, val date: Long)
data class Subscription(val merchant: Merchant, val monthly: Double, val lastDate: Long, val bankShort: String, val count: Int)
data class BudgetStatus(val label: String, val spent: Double, val budget: Double) {
    val fraction: Float get() = if (budget <= 0) 0f else (spent / budget).toFloat()
}

object MoneyCalc {
    fun monthOf(ms: Long): YearMonth = YearMonth.from(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    /** Spending excludes self-transfers to own cards/accounts only when obvious; ATM withdrawals count as spend. */
    fun monthSpend(txns: List<Txn>, month: YearMonth = YearMonth.now()): Double =
        txns.filter { it.type == TxnType.DEBIT && monthOf(it.date) == month }.sumOf { it.amount }

    fun categorySpend(txns: List<Txn>, month: YearMonth = YearMonth.now()): Map<String, Double> =
        txns.filter { it.type == TxnType.DEBIT && monthOf(it.date) == month }
            .groupBy { it.merchant.category }.mapValues { e -> e.value.sumOf { it.amount } }

    /** Latest known balance per bank account / card (from "Avl bal" in SMS). */
    fun balances(txns: List<Txn>): List<AccountBalance> =
        txns.filter { it.balance != null && it.mode != "Credit Card" }
            .groupBy { it.bank.code + "|" + (it.account ?: "") }
            .values.map { l -> l.maxBy { it.date } }
            .map { AccountBalance(it.bank, it.account, it.balance ?: 0.0, it.date) }
            .sortedByDescending { it.balance }

    /** Recurring auto-debits seen in the last ~100 days = active subscriptions. */
    fun subscriptions(txns: List<Txn>, now: Long = System.currentTimeMillis()): List<Subscription> {
        val since = now - 100L * 86_400_000L
        return txns.filter { it.type == TxnType.DEBIT && it.isAutoPay && it.date >= since && it.merchant.key != "payment" }
            .groupBy { it.merchant.key }
            .values.map { l ->
                val last = l.maxBy { it.date }
                Subscription(last.merchant, last.amount, last.date, last.bank.short, l.size)
            }
            .sortedByDescending { it.monthly }
    }

    fun budgets(txns: List<Txn>, prefs: MoneyPrefs): List<BudgetStatus> {
        val out = ArrayList<BudgetStatus>()
        if (prefs.monthlyBudget > 0) out += BudgetStatus("Total", monthSpend(txns), prefs.monthlyBudget)
        val cs = categorySpend(txns)
        prefs.categoryBudgets().forEach { (cat, b) -> out += BudgetStatus(cat, cs[cat] ?: 0.0, b) }
        return out
    }
}
