package com.autopay.alerts.data

import java.util.Locale

object SmsParser {

    private val amountRx = Regex("""(?i)(?:rs\.?|inr\.?|₹|rupees)\s*[:.]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    private val balanceCtx = Regex("""(?i)(bal|balance|limit|lmt|avl|avbl|available)[^0-9]{0,22}$""")
    private val otpRx = Regex("""(?i)\b(otp|one[- ]time password|verification code|cvv|passcode)\b""")
    private val skipRx = Regex("""(?i)(has requested|collect request|requested money|request of rs|declined|\bfailed\b|unsuccessful|not successful|could not be|insufficient|will be credited|reversal initiated)""")
    private val promoRx = Regex("""(?i)(pre-?approved|apply now|t&c apply|click here|limited period|upto rs|up to rs|get rs|win rs|cashback of|offer|lowest emi)""")

    private val futureDebitRx = Regex("""(?i)(will be (?:auto[- ]?)?(?:debited|deducted|charged|processed|presented)|to be debited|is due|due on|due date|due by|payable by|scheduled (?:for|on)|upcoming|next (?:debit|payment|due|charge|billing|deduction|instalment|installment)|pre[- ]?debit|is set ?up|has been set ?up|successfully set ?up|(?:mandate|autopay|auto pay|auto-pay|standing instruction|e-mandate|emandate|nach)[^.]{0,50}?(?:created|registered|activated|enabled|set up|setup|successful|approved|is active|registered successfully))""")
    private val futurePhrases = Regex("""(?i)(will be (?:auto[- ]?)?(?:debited|deducted|charged|credited|processed|presented)|to be (?:debited|credited)|is due|due on|next (?:debit|payment|due|charge|deduction))""")
    private val mandateSetupRx = Regex("""(?i)((?:mandate|autopay|auto pay|auto-pay|standing instruction|e-mandate|emandate|nach|subscription)[^.]{0,50}?(?:created|registered|activated|enabled|set up|setup|successful|approved|is active)|is set ?up|has been set ?up|successfully set ?up)""")
    private val autoPayRx = Regex("""(?i)(auto[- ]?pay|auto[- ]?debit|e-?mandate|mandate|standing instruction|\bsi\b|\bnach\b|\bach\b|\becs\b|recurring|subscription|upi-?mandate|pre-?debit)""")

    private val debitRx = Regex("""(?i)(debited|\bdebit of\b|\bdebit for\b|\bspent\b|withdrawn|withdrawal|\bpaid\b|\bsent\b|purchase|deducted|\bdr\b\.?|txn of|transferred to|trf to|payment of|charged|used for)""")
    private val creditRx = Regex("""(?i)(credited|\bcredit of\b|received|deposited|\brefund(?:ed)?\b|added to|\bcr\b\.?\s+to|transferred from)""")

    private val maskedRx = Regex("""[xX*]{2,}\s?-?([0-9]{3,6})\b""")
    private val acctRx = Regex("""(?i)(?:a/c|a/c no\.?|acct|account|\bac\b|card(?: no\.?)?|card ending(?: with)?|ending)\s*(?:no\.?|number|ending)?\s*[:\-]?\s*[xX*.\s]*([0-9]{3,6})\b""")

    data class Amount(val value: Double, val isBalance: Boolean, val start: Int)

    fun normalize(body: String): String =
        body.lowercase(Locale.ROOT)
            .replace("credit card", "ccard")
            .replace("debit card", "dcard")
            .replace("credit limit", "climit")
            .replace(Regex("\\s+"), " ")

    // e.g. SBI: "A/C X1234 debited by 250.00" (no Rs prefix)
    private val bareAmountRx = Regex("""(?i)(?:debited|credited|debit|credit|deposited|withdrawn)(?:\s+(?:by|for|with|of|amt|amount))?\s*[:\-]?\s*([0-9][0-9,]*\.[0-9]{1,2}|[0-9][0-9,]{0,9})(?![0-9a-z/\-])""")

    fun findAmounts(body: String): List<Amount> {
        val list = amountRx.findAll(body).mapNotNull { m ->
            val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            val before = body.substring(maxOf(0, m.range.first - 30), m.range.first)
            Amount(v, balanceCtx.containsMatchIn(before), m.range.first)
        }.toMutableList()
        if (list.none { !it.isBalance }) {
            bareAmountRx.find(body)?.let { m ->
                m.groupValues[1].replace(",", "").toDoubleOrNull()?.let { list += Amount(it, false, m.groups[1]!!.range.first) }
            }
        }
        return list.sortedBy { it.start }
    }

    fun extractAccount(body: String): String? {
        val m = maskedRx.find(body)?.groupValues?.get(1) ?: acctRx.find(body)?.groupValues?.get(1)
        return m?.let { "XX" + it.takeLast(4) }
    }

    fun detectType(norm: String): TxnType? {
        val cleaned = futurePhrases.replace(norm, " ")
        val d = debitRx.find(cleaned)?.range?.first ?: Int.MAX_VALUE
        val c = creditRx.find(cleaned)?.range?.first ?: Int.MAX_VALUE
        return when {
            d == Int.MAX_VALUE && c == Int.MAX_VALUE -> null
            d <= c -> TxnType.DEBIT
            else -> TxnType.CREDIT
        }
    }

    private fun mode(norm: String): String = when {
        Regex("""(mandate|autopay|auto pay|auto-pay|\bnach\b|\becs\b|standing instruction|\bsi\b)""").containsMatchIn(norm) -> "AutoPay"
        norm.contains("upi") || norm.contains("vpa") -> "UPI"
        norm.contains("atm") || norm.contains("cash withdrawal") -> "ATM"
        norm.contains("neft") -> "NEFT"
        norm.contains("imps") -> "IMPS"
        norm.contains("rtgs") -> "RTGS"
        norm.contains("ccard") -> "Credit Card"
        norm.contains("dcard") || norm.contains(" pos ") || norm.contains("card") -> "Card"
        else -> "Bank"
    }

    /** Quick check whether a message looks like it came from a bank / wallet. */
    fun isBankMessage(sender: String, body: String): Boolean {
        if (BankRegistry.isPhoneNumber(sender)) return false
        if (BankRegistry.detectBySender(sender) != null) return true
        val n = normalize(body)
        return findAmounts(body).isNotEmpty() && (debitRx.containsMatchIn(n) || creditRx.containsMatchIn(n)) &&
            (n.contains("a/c") || n.contains("acct") || n.contains("account") || n.contains("upi") || n.contains("card"))
    }

    fun parse(id: Long, sender: String, body: String, date: Long): List<Parsed> {
        if (body.isBlank()) return emptyList()
        if (BankRegistry.isPhoneNumber(sender)) return emptyList()
        if (otpRx.containsMatchIn(body)) return emptyList()

        val norm = normalize(body)
        val amounts = findAmounts(body)
        val txnAmount = amounts.firstOrNull { !it.isBalance }?.value ?: return emptyList()
        if (txnAmount <= 0.0 || txnAmount > 50_000_000) return emptyList()
        val balance = amounts.firstOrNull { it.isBalance }?.value

        val senderBank = BankRegistry.detectBySender(sender)
        val bodyBank = BankRegistry.detect(sender, body)
        val hasAcct = norm.contains("a/c") || norm.contains("acct") || norm.contains("account") ||
            norm.contains("upi") || norm.contains("card") || norm.contains("wallet") || maskedRx.containsMatchIn(body)
        if (senderBank == null && !(bodyBank != null && hasAcct) && !hasAcct) return emptyList()

        val bank = senderBank ?: bodyBank ?: BankRegistry.fromSender(sender)
        val account = extractAccount(body)
        val isAuto = autoPayRx.containsMatchIn(norm)
        val out = ArrayList<Parsed>(2)

        val type = detectType(norm)
        val skip = skipRx.containsMatchIn(norm) || (promoRx.containsMatchIn(norm) && !Regex("(debited|credited)").containsMatchIn(norm))

        if (type != null && !skip) {
            val res = MerchantRegistry.resolve(body, norm, type)
            out += Parsed.Transaction(
                Txn(
                    id = id, date = date, amount = txnAmount, type = type, bank = bank, account = account,
                    merchant = res.merchant, counterparty = res.counterparty, viaApp = res.viaApp,
                    mode = mode(norm), isAutoPay = isAuto && type == TxnType.DEBIT, balance = balance,
                    sender = sender, body = body,
                )
            )
        }

        // Upcoming auto-debit / mandate / bill due
        if (futureDebitRx.containsMatchIn(norm) && !norm.contains("will be credited") && !promoRx.containsMatchIn(norm)) {
            val isSetup = mandateSetupRx.containsMatchIn(norm)
            // When the message is also a completed debit, only look at the text after "next ..."
            val searchText = if (type == TxnType.DEBIT && out.isNotEmpty()) {
                val idx = Regex("""(?i)next (?:debit|payment|due|charge|billing|deduction)""").find(body)?.range?.first
                if (idx != null) body.substring(idx) else null
            } else body
            if (searchText != null) {
                var due = DateParser.findDueDate(searchText, date)
                var source = if (isSetup) "AutoPay mandate" else "Pre-debit alert"
                if (due == null && isSetup && isAuto) {
                    due = DateParser.toMs(DateParser.toLocal(date).plusMonths(1))
                    source = "Mandate (estimated monthly)"
                }
                if (due != null) {
                    val res = MerchantRegistry.resolve(body, norm, TxnType.DEBIT)
                    val m = if (res.merchant.key == "payment") {
                        if (norm.contains("ccard")) Merchant("ccbill", "Credit Card Bill", 0xFF37474F, "Bills")
                        else Merchant("autodebit", "Auto Debit", 0xFF5B3DF5, "Other")
                    } else res.merchant
                    out += Parsed.Upcoming(
                        UpcomingDebit(
                            key = "e_${m.key}_${txnAmount.toLong()}_$due",
                            merchant = m, amount = txnAmount, dueDate = due,
                            bankName = bank.name, bankShort = bank.short, bankColor = bank.color,
                            source = source, createdAt = date, smsBody = body,
                        ),
                        isMandateSetup = isSetup,
                    )
                }
            }
        }
        return out
    }
}
