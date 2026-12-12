package com.autopay.alerts.data

import java.util.Locale

/**
 * Reads payment notifications from UPI and bank apps. From 1 Jan 2027 banks may skip SMS for
 * transactions of ₹500 or less, so these notifications fill the gap. Only the apps below are read:
 * Android guarantees the package name, so a notification can't pretend to be PhonePe or GPay.
 */
object NotifParser {

    data class PayApp(val pkg: String, val name: String, val bankCode: String, val color: Long)

    val apps = listOf(
        PayApp("com.phonepe.app", "PhonePe", "PHONEPE", 0xFF5F259F),
        PayApp("com.google.android.apps.nbu.paisa.user", "Google Pay", "GPAY", 0xFF1A73E8),
        PayApp("net.one97.paytm", "Paytm", "PAYTM", 0xFF00BAF2),
        PayApp("in.org.npci.upiapp", "BHIM", "BHIM", 0xFF00796B),
        PayApp("com.dreamplug.androidapp", "CRED", "CRED", 0xFF1C1C1C),
        PayApp("com.mobikwik_new", "MobiKwik", "MOBIKWIK", 0xFF1E88E5),
        PayApp("in.amazon.mShop.android.shopping", "Amazon Pay", "AMAZONPAY", 0xFFFF9900),
        PayApp("com.freecharge.android", "Freecharge", "FREECHARGE", 0xFFF26B21),
        PayApp("com.naviapp", "Navi", "NAVI", 0xFF00B386),
        PayApp("money.jupiter", "Jupiter", "JUPITER", 0xFFFF6A3D),
        PayApp("com.nextbillion.groww", "Groww", "GROWW", 0xFF00B386),
        PayApp("com.myairtelapp", "Airtel Thanks", "AIRTELPB", 0xFFE40000),
        PayApp("indwin.c3.shareapp", "slice", "SLICE", 0xFF6E3BFF),
        PayApp("com.fampay.in", "FamPay", "FAMPAY", 0xFFFFAD00),
        PayApp("com.epifi.paisa", "Fi Money", "FI", 0xFF00B899),
        PayApp("com.msf.kbank.mobile811", "Kotak 811", "KOTAK", 0xFFED1C24),
        PayApp("com.sbi.lotusintouch", "SBI YONO", "SBI", 0xFF22409A),
        PayApp("com.snapwork.hdfc", "HDFC Bank", "HDFC", 0xFF004C8F),
        PayApp("com.csam.icici.bank.imobile", "ICICI iMobile", "ICICI", 0xFFB02A30),
        PayApp("com.axis.mobile", "Axis Mobile", "AXIS", 0xFF97144D),
        PayApp("com.msf.kbank.mobile", "Kotak", "KOTAK", 0xFFED1C24),
        PayApp("com.bankofbaroda.mconnect", "bob World", "BOB", 0xFFF26522),
        PayApp("com.fedmobile", "FedMobile", "FEDERAL", 0xFFE89F00),
        PayApp("com.canarabank.mobility", "Canara ai1", "CANARA", 0xFF0091D5),
        PayApp("com.idfcfirstbank.optimus", "IDFC First", "IDFC", 0xFF9C1D26),
    )
    private val byPkg = apps.associateBy { it.pkg }
    fun appFor(pkg: String): PayApp? = byPkg[pkg]

    private val amountRx = Regex("""(?i)(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    private val skipRx = Regex(
        """(?i)(cashback|offer|reward|coupon|scratch|\bwin\b|won\b|request(ed)?\b|requesting|reminder|\bdue\b|pay now|pending|failed|failure|declined|unsuccessful|""" +
            """expir|refer|invite|\bkyc\b|limit|collect|processing|in progress|reversed|refund initiated|will be|get ₹|earn|bonus|loan|emi of|pre-?approved|""" +
            """add money to|split|remind|insufficient|try again|could not|couldn't)"""
    )
    private val creditRx = Regex("""(?i)(received|credited|sent you|paid you|has sent|added to your (bank|account|a/c)|deposited|you got|money in)""")
    private val debitRx = Regex("""(?i)(\bpaid\b|\bsent\b|payment of|payment to|paid to|debited|spent|transferred|payment successful|money sent|recharge (successful|done))""")

    private val namePaidYou = Regex("""^\s*([A-Za-z][A-Za-z .'&-]{1,32}?)\s+(?:has\s+)?(?:sent|paid)\s+you""", RegexOption.IGNORE_CASE)
    private val toRx = Regex("""(?i)\bto\s+([A-Za-z][A-Za-z0-9 .'&@-]{1,32}?)(?=\s+(?:on|via|using|for|successfully|is|has|at|from|with|through)\b|[.,!|·₹]|$)""")
    private val fromRx = Regex("""(?i)\bfrom\s+([A-Za-z][A-Za-z0-9 .'&@-]{1,32}?)(?=\s+(?:on|via|using|for|successfully|is|has|at|to|in|with|through)\b|[.,!|·₹]|$)""")
    private val reject = setOf("your", "you", "bank", "account", "a/c", "upi", "wallet", "phonepe", "paytm", "gpay", "google pay", "bhim", "the", "self")

    private fun clean(raw: String?): String? {
        var s = raw?.trim()?.trimEnd('.', '-', '\'') ?: return null
        if (s.contains('@')) s = s.substringBefore('@').replace(Regex("[._\\-\\d]"), " ").trim()
        if (s.length < 2) return null
        val low = s.lowercase(Locale.ROOT)
        if (low in reject || reject.any { low.startsWith("$it ") } || low.contains("bank") || low.contains("xx")) return null
        return s.split(Regex("\\s+")).joinToString(" ") { w ->
            if (w.length <= 3 && w.all { it.isUpperCase() }) w else w.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }.take(26)
    }

    /** Builds a transaction from a notification, or null when it is not a completed payment. */
    fun parse(pkg: String, title: String, text: String, time: Long, id: Long): Txn? {
        val app = appFor(pkg) ?: return null
        val full = (title.trim() + " · " + text.trim()).replace('\n', ' ')
        if (skipRx.containsMatchIn(full)) return null
        val amount = amountRx.find(full)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        if (amount <= 0 || amount > 5_000_000) return null

        val cIdx = creditRx.find(full)?.range?.first ?: Int.MAX_VALUE
        val dIdx = debitRx.find(full)?.range?.first ?: Int.MAX_VALUE
        // "Ramesh paid you ₹200" is a credit even though it contains "paid"
        val type = when {
            Regex("""(?i)(sent|paid)\s+you""").containsMatchIn(full) -> TxnType.CREDIT
            cIdx == Int.MAX_VALUE && dIdx == Int.MAX_VALUE -> return null
            cIdx < dIdx -> TxnType.CREDIT
            else -> TxnType.DEBIT
        }

        val cp = when (type) {
            TxnType.CREDIT -> clean(namePaidYou.find(text)?.groupValues?.get(1))
                ?: clean(fromRx.find(full)?.groupValues?.get(1))
                ?: clean(namePaidYou.find(title)?.groupValues?.get(1))
            TxnType.DEBIT -> clean(toRx.find(full)?.groupValues?.get(1))
        }

        val norm = SmsParser.normalize(full)
        val known = MerchantRegistry.matchKnown(norm, skipWallets = true)
        val merchant = when {
            type == TxnType.DEBIT && known != null -> known
            cp != null -> MerchantRegistry.genericMerchant(cp, "Transfer")
            type == TxnType.CREDIT -> Merchant("credit", "Money Received", 0xFF16A34A, "Transfer")
            else -> Merchant("payment", "UPI Payment", 0xFF757575, "Other")
        }
        val bank = BankRegistry.byCode(app.bankCode) ?: Bank(app.bankCode, app.name, app.name.uppercase(Locale.ROOT).take(10), app.color)
        return Txn(
            id = id, date = time, amount = amount, type = type, bank = bank, account = null,
            merchant = merchant, counterparty = cp, viaApp = app.name, mode = "UPI",
            isAutoPay = Regex("""(?i)(autopay|auto pay|mandate|subscription)""").containsMatchIn(full),
            balance = null, sender = app.name, body = full,
        )
    }
}
