package com.autopay.alerts.data

enum class TxnType { DEBIT, CREDIT }

data class Bank(
    val code: String,
    val name: String,
    val short: String,
    val color: Long,
)

data class Merchant(
    val key: String,
    val name: String,
    val color: Long,
    val category: String,
)

data class Txn(
    val id: Long,
    val date: Long,
    val amount: Double,
    val type: TxnType,
    val bank: Bank,
    val account: String?,
    val merchant: Merchant,
    val counterparty: String?,
    val viaApp: String?,
    val mode: String,
    val isAutoPay: Boolean,
    val balance: Double?,
    val sender: String,
    val body: String,
    /** Money moved between the user's own accounts / own credit card bill — not real spend or income. */
    val selfTransfer: Boolean = false,
) {
    val isSpend: Boolean get() = type == TxnType.DEBIT && !selfTransfer
    val isIncome: Boolean get() = type == TxnType.CREDIT && !selfTransfer
}

data class UpcomingDebit(
    val key: String,
    val merchant: Merchant,
    val amount: Double,
    val dueDate: Long,
    val bankName: String,
    val bankShort: String,
    val bankColor: Long,
    val source: String,
    val createdAt: Long,
    val smsBody: String?,
)

data class FraudAlert(
    val id: Long,
    val date: Long,
    val sender: String,
    val body: String,
    val score: Int,
    val level: String,
    val reasons: List<String>,
    val links: List<String>,
)

data class ScanResult(
    val totalMessages: Int,
    val bankMessages: Int,
    val txns: List<Txn>,
    val upcoming: List<UpcomingDebit>,
    val fraud: List<FraudAlert>,
    val scannedAt: Long,
    val credit: CreditHealth = CreditHealth(),
    /** Senders whose messages looked like bank alerts but are not verified (ignored in totals). */
    val ignoredSenders: List<Pair<String, Int>> = emptyList(),
) {
    val banks: List<Bank> by lazy {
        txns.groupBy { it.bank.code }
            .entries.sortedByDescending { it.value.size }
            .map { it.value.first().bank }
    }

    companion object {
        val EMPTY = ScanResult(0, 0, emptyList(), emptyList(), emptyList(), 0L)
    }
}

sealed class Parsed {
    data class Transaction(val txn: Txn) : Parsed()
    data class Upcoming(val item: UpcomingDebit, val isMandateSetup: Boolean) : Parsed()
}
