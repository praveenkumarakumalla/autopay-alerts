package com.autopay.alerts.data

import kotlin.math.abs

/** Detects transfers between the user's own accounts so they don't count as spending / income. */
object SelfTransfer {
    private val selfKw = Regex("""(?i)(\bself\b|own a/?c|own account|to self|self[- ]transfer|between (your|own) accounts|sweep (in|out)|auto[- ]?sweep|fd (opened|created|booked)|transfer to fd|rd instal)""")

    private fun tokens(s: String) = s.lowercase().split(Regex("[^a-z]+")).filter { it.length >= 3 }

    fun nameMatches(counterparty: String?, myNames: List<String>): Boolean {
        if (counterparty.isNullOrBlank()) return false
        val cp = tokens(counterparty).toSet()
        if (cp.isEmpty()) return false
        return myNames.any { n ->
            val mine = tokens(n)
            mine.size >= 1 && (mine.all { it in cp } || (mine.size >= 2 && cp.size >= 2 && cp.all { it in mine }))
        }
    }

    /** Quick check for a single new SMS (no pairing possible). */
    fun isObviousSelf(t: Txn, myNames: List<String>): Boolean =
        selfKw.containsMatchIn(t.body) || t.merchant.key == "ccbill" ||
            (t.type == TxnType.CREDIT && t.mode == "Credit Card") || nameMatches(t.counterparty, myNames)

    fun mark(list: List<Txn>, myNames: List<String>): List<Txn> {
        val ids = HashSet<Long>()
        list.forEach { if (isObviousSelf(it, myNames)) ids += it.id }
        // Pair a debit in one account with the same-amount credit in another own account within 20 minutes
        val creditsByAmt = list.filter { it.type == TxnType.CREDIT }.groupBy { Math.round(it.amount * 100) }
        val used = HashSet<Long>()
        list.filter { it.type == TxnType.DEBIT }.forEach { d ->
            val c = creditsByAmt[Math.round(d.amount * 100)]?.firstOrNull { c ->
                c.id !in used && abs(c.date - d.date) <= 20 * 60_000L &&
                    (c.bank.code != d.bank.code || (c.account != null && d.account != null && c.account != d.account))
            }
            if (c != null) { used += c.id; ids += c.id; ids += d.id }
        }
        return list.map { if (it.id in ids && !it.selfTransfer) it.copy(selfTransfer = true) else it }
    }
}
