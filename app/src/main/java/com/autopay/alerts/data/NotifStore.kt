package com.autopay.alerts.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Saves UPI-app payments on the phone (notifications disappear, SMS inbox doesn't keep them). */
class NotifStore(ctx: Context) {
    private val file = File(ctx.applicationContext.filesDir, "upi_notif_txns.json")

    @Synchronized
    fun load(): List<Txn> = try {
        if (!file.exists()) emptyList() else {
            val a = JSONArray(file.readText())
            (0 until a.length()).mapNotNull { i -> fromJson(a.getJSONObject(i)) }
        }
    } catch (e: Exception) { emptyList() }

    /** Adds a payment unless the same one was saved in the last 5 minutes (apps re-post notifications). */
    @Synchronized
    fun add(t: Txn): Boolean {
        val list = load()
        val dup = list.any { it.type == t.type && kotlin.math.abs(it.amount - t.amount) < 0.01 &&
            it.counterparty == t.counterparty && kotlin.math.abs(it.date - t.date) < 5 * 60_000L }
        if (dup) return false
        val cutoff = System.currentTimeMillis() - 400L * 86_400_000L
        val keep = (list + t).filter { it.date >= cutoff }.sortedByDescending { it.date }.take(4000)
        val a = JSONArray(); keep.forEach { a.put(toJson(it)) }
        file.writeText(a.toString())
        return true
    }

    private fun toJson(t: Txn) = JSONObject().apply {
        put("id", t.id); put("d", t.date); put("a", t.amount); put("t", t.type.name)
        put("bc", t.bank.code); put("bn", t.bank.name); put("bs", t.bank.short); put("bcol", t.bank.color)
        put("mk", t.merchant.key); put("mn", t.merchant.name); put("mc", t.merchant.color); put("mcat", t.merchant.category)
        put("cp", t.counterparty ?: ""); put("via", t.viaApp ?: ""); put("auto", t.isAutoPay); put("body", t.body)
    }

    private fun fromJson(o: JSONObject): Txn? = try {
        Txn(
            id = o.getLong("id"), date = o.getLong("d"), amount = o.getDouble("a"), type = TxnType.valueOf(o.getString("t")),
            bank = Bank(o.getString("bc"), o.getString("bn"), o.getString("bs"), o.getLong("bcol")), account = null,
            merchant = Merchant(o.getString("mk"), o.getString("mn"), o.getLong("mc"), o.getString("mcat")),
            counterparty = o.optString("cp").ifBlank { null }, viaApp = o.optString("via").ifBlank { null }, mode = "UPI",
            isAutoPay = o.optBoolean("auto"), balance = null, sender = o.optString("via"), body = o.optString("body"),
        )
    } catch (e: Exception) { null }
}
