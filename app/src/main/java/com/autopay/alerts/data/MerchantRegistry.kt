package com.autopay.alerts.data

import java.util.Locale

object MerchantRegistry {

    data class Resolution(val merchant: Merchant, val counterparty: String?, val viaApp: String?)

    private class Known(val merchant: Merchant, keywords: List<String>) {
        val patterns: List<Regex> = keywords.map { Regex("(?<![a-z0-9])" + Regex.escape(it) + "(?![a-z0-9])") }
        fun matches(text: String) = patterns.any { it.containsMatchIn(text) }
    }

    private fun m(key: String, name: String, color: Long, cat: String, vararg kw: String) =
        Known(Merchant(key, name, color, cat), kw.toList())

    // Specific first: "amazon pay" before "amazon", "google pay" before "google".
    private val known = listOf(
        m("netflix", "Netflix", 0xFFE50914, "Entertainment", "netflix"),
        m("spotify", "Spotify", 0xFF1DB954, "Entertainment", "spotify"),
        m("youtube", "YouTube Premium", 0xFFFF0000, "Entertainment", "youtube", "youtubepremium"),
        m("prime", "Amazon Prime", 0xFF00A8E1, "Entertainment", "amazon prime", "prime video", "primevideo"),
        m("hotstar", "JioHotstar", 0xFF0F1E5A, "Entertainment", "hotstar", "jiohotstar"),
        m("sonyliv", "SonyLIV", 0xFF333333, "Entertainment", "sonyliv", "sony liv"),
        m("zee5", "ZEE5", 0xFF8230C6, "Entertainment", "zee5"),
        m("aha", "aha", 0xFFFF6D00, "Entertainment", "aha video", "ahavideo"),
        m("bookmyshow", "BookMyShow", 0xFFC4242B, "Entertainment", "bookmyshow"),
        m("apple", "Apple Services", 0xFF555555, "Entertainment", "apple.com", "apple services", "itunes", "apple media"),
        m("googleplay", "Google Play", 0xFF01875F, "Entertainment", "google play", "googleplay", "google one", "google cloud", "google workspace"),
        m("amazonpay", "Amazon Pay", 0xFFFF9900, "Wallet", "amazon pay", "amazonpay"),
        m("googlepay", "Google Pay", 0xFF1A73E8, "Wallet", "google pay", "gpay", "googlepay"),
        m("phonepe", "PhonePe", 0xFF5F259F, "Wallet", "phonepe", "phone pe"),
        m("paytm", "Paytm", 0xFF00BAF2, "Wallet", "paytm"),
        m("mobikwik", "MobiKwik", 0xFF1E88E5, "Wallet", "mobikwik", "mobi kwik"),
        m("cred", "CRED", 0xFF1C1C1C, "Finance", "cred", "dreamplug"),
        m("bhim", "BHIM", 0xFF00796B, "Wallet", "bhim"),
        m("amazon", "Amazon", 0xFFFF9900, "Shopping", "amazon", "amzn", "amazon.in"),
        m("flipkart", "Flipkart", 0xFF2874F0, "Shopping", "flipkart"),
        m("myntra", "Myntra", 0xFFFF3F6C, "Shopping", "myntra"),
        m("meesho", "Meesho", 0xFF9F2089, "Shopping", "meesho"),
        m("ajio", "AJIO", 0xFF2C4152, "Shopping", "ajio"),
        m("nykaa", "Nykaa", 0xFFFC2779, "Shopping", "nykaa"),
        m("zomato", "Zomato", 0xFFE23744, "Food", "zomato"),
        m("swiggy", "Swiggy", 0xFFFC8019, "Food", "swiggy", "instamart"),
        m("dominos", "Domino's", 0xFF006491, "Food", "dominos", "domino's", "jubilant foodworks"),
        m("kfc", "KFC", 0xFFA3080C, "Food", "kfc"),
        m("mcdonalds", "McDonald's", 0xFFDA291C, "Food", "mcdonald", "mcdonalds"),
        m("blinkit", "Blinkit", 0xFFE5B800, "Grocery", "blinkit", "grofers"),
        m("zepto", "Zepto", 0xFF5E17EB, "Grocery", "zepto", "kiranakart"),
        m("bigbasket", "BigBasket", 0xFF84C225, "Grocery", "bigbasket", "big basket"),
        m("dmart", "DMart", 0xFF00843D, "Grocery", "dmart", "avenue supermarts"),
        m("uber", "Uber", 0xFF000000, "Travel", "uber"),
        m("ola", "Ola", 0xFF34B233, "Travel", "ola", "olacabs", "ani technologies"),
        m("rapido", "Rapido", 0xFFE6B800, "Travel", "rapido"),
        m("irctc", "IRCTC", 0xFF1B3B7A, "Travel", "irctc"),
        m("makemytrip", "MakeMyTrip", 0xFFE73C33, "Travel", "makemytrip"),
        m("redbus", "redBus", 0xFFD84E55, "Travel", "redbus"),
        m("indigo", "IndiGo", 0xFF001B94, "Travel", "indigo", "interglobe"),
        m("fastag", "FASTag", 0xFF2E7D32, "Travel", "fastag", "netc"),
        m("airtel", "Airtel", 0xFFE40000, "Recharge", "airtel"),
        m("jio", "Jio", 0xFF0A3A8C, "Recharge", "jio", "reliance jio"),
        m("vi", "Vi (Vodafone Idea)", 0xFFEE2737, "Recharge", "vodafone", "vodafone idea", "vi postpaid", "vi prepaid"),
        m("bsnl", "BSNL", 0xFF1565C0, "Recharge", "bsnl"),
        m("tataplay", "Tata Play", 0xFF5A2D82, "Recharge", "tata play", "tatasky", "tata sky"),
        m("electricity", "Electricity Bill", 0xFFFFA000, "Bills", "electricity", "bescom", "tsspdcl", "tgspdcl", "apspdcl", "apepdcl", "apcpdcl", "tneb", "tangedco", "msedcl", "power bill", "tsnpdcl"),
        m("gas", "Gas Cylinder", 0xFFEF6C00, "Bills", "indane", "hp gas", "bharat gas", "bharatgas", "piped gas", "gail gas"),
        m("water", "Water Bill", 0xFF0288D1, "Bills", "water bill", "jal board", "hmwssb"),
        m("broadband", "Broadband", 0xFF3949AB, "Bills", "act fibernet", "hathway", "broadband", "fibernet"),
        m("sip", "SIP / Mutual Fund", 0xFF2E7D32, "Investment", "sip", "mutual fund", "bse star", "nse mfss", "cams", "kfintech"),
        m("zerodha", "Zerodha", 0xFF387ED1, "Investment", "zerodha"),
        m("groww", "Groww", 0xFF00B386, "Investment", "groww", "nextbillion"),
        m("upstox", "Upstox", 0xFF5A2D9C, "Investment", "upstox"),
        m("bajaj", "Bajaj Finance", 0xFF0072BC, "Loan", "bajaj finance", "bajaj finserv"),
        m("emi", "Loan EMI", 0xFF6D4C41, "Loan", "emi", "loan"),
        m("lic", "LIC", 0xFFFFB300, "Insurance", "lic", "life insurance corporation"),
        m("insurance", "Insurance", 0xFF00897B, "Insurance", "insurance", "policybazaar", "premium"),
        m("fuel", "Fuel", 0xFFFF6F00, "Fuel", "petrol", "fuel", "iocl", "indian oil", "hpcl", "bpcl", "bharat petroleum", "hp petrol"),
        m("atm", "ATM Withdrawal", 0xFF455A64, "ATM", "atm", "cash withdrawal"),
        m("salary", "Salary", 0xFF2E7D32, "Salary", "salary", "sal credit"),
        m("interest", "Interest", 0xFF43A047, "Income", "interest credited", "int.pd", "int pd", "interest paid"),
        m("ccbill", "Credit Card Bill", 0xFF37474F, "Bills", "credit card payment", "ccard payment", "card bill"),
    )

    private val vpaRx = Regex("""([a-zA-Z0-9.\-_]{2,})@([a-zA-Z]{2,})""")

    private val toRx = Regex("""(?i)\b(?:trf to|paid to|sent to|transfer(?:red)? to|to)\s+(?:vpa\s+|a/c\s+)?([A-Za-z][A-Za-z0-9 .&'_@-]{1,40}?)(?=\s+(?:on|via|refno|ref|upi|a/c|for|at|from|is|has|with|txn|imps|neft|dated|avl|bal)\b|[.,;:()]|$)""")
    private val fromRx = Regex("""(?i)\b(?:received from|transfer from|credited by|deposited by|from|by|frm)\s+(?:vpa\s+|a/c\s+)?([A-Za-z][A-Za-z0-9 .&'_@-]{1,40}?)(?=\s+(?:on|via|refno|ref|upi|a/c|for|at|to|is|has|with|txn|imps|neft|dated|avl|bal)\b|[.,;:()]|$)""")
    private val atRx = Regex("""(?i)\b(?:at|towards|for)\s+([A-Za-z][A-Za-z0-9 .&'_-]{1,40}?)(?=\s+(?:on|via|refno|ref|txn|using|from|is|has|with|dated|avl|bal)\b|[.,;:()]|$)""")
    private val infoRx = Regex("""(?i)\binfo[:\s-]+(?:upi/)?(?:[A-Za-z]{2,6}/)?(?:\d+/)?([A-Za-z][A-Za-z .]{2,30})""")

    private val reject = setOf(
        "your", "you", "a/c", "ac", "acct", "account", "bank", "the", "mobile", "upi", "card", "rs", "inr",
        "beneficiary", "merchant", "self", "a", "an", "xx", "ur", "us", "it", "this", "number", "no", "rupees",
        "avl", "bal", "balance", "ref", "txn", "transaction", "imps", "neft", "rtgs", "dear", "customer", "info",
        "vpa", "net banking", "netbanking", "linked", "debit", "credit", "atm", "pos", "today", "tomorrow",
        "dispute", "details", "more", "help", "query", "queries", "assistance", "date", "your a", "block",
    )

    private val handleToApp = mapOf(
        "okhdfcbank" to "Google Pay", "okaxis" to "Google Pay", "okicici" to "Google Pay", "oksbi" to "Google Pay",
        "ybl" to "PhonePe", "ibl" to "PhonePe", "axl" to "PhonePe",
        "paytm" to "Paytm", "ptyes" to "Paytm", "ptaxis" to "Paytm", "pthdfc" to "Paytm", "ptsbi" to "Paytm",
        "ikwik" to "MobiKwik", "apl" to "Amazon Pay", "yapl" to "Amazon Pay", "rapl" to "Amazon Pay",
        "upi" to "BHIM", "axisb" to "CRED", "fam" to "FamPay", "jupiteraxis" to "Jupiter", "slc" to "slice",
        "freecharge" to "Freecharge", "waicici" to "WhatsApp Pay", "wahdfcbank" to "WhatsApp Pay",
    )

    private val appWords = listOf(
        "phonepe" to "PhonePe", "google pay" to "Google Pay", "gpay" to "Google Pay", "paytm" to "Paytm",
        "mobikwik" to "MobiKwik", "bhim" to "BHIM", "cred" to "CRED", "amazon pay" to "Amazon Pay",
        "whatsapp" to "WhatsApp Pay", "freecharge" to "Freecharge",
    )

    private val palette = listOf(
        0xFF5B3DF5, 0xFF00897B, 0xFFD81B60, 0xFF3949AB, 0xFF6D4C41, 0xFFF4511E,
        0xFF00ACC1, 0xFF7CB342, 0xFF8E24AA, 0xFF546E7A, 0xFFC0CA33, 0xFF039BE5,
    )

    fun colorFor(name: String): Long = palette[(name.lowercase().hashCode() and 0x7fffffff) % palette.size]

    fun genericMerchant(name: String, category: String): Merchant =
        Merchant("g_" + name.lowercase(Locale.ROOT).replace(" ", "_"), name, colorFor(name), category)

    fun fromStored(key: String, name: String, color: Long, category: String) = Merchant(key, name, color, category)

    fun matchKnown(norm: String, skipWallets: Boolean): Merchant? {
        for (k in known) {
            if (skipWallets && k.merchant.category == "Wallet") continue
            if (k.matches(norm)) return k.merchant
        }
        return null
    }

    fun detectVia(norm: String, vpaHandle: String?): String? {
        if (vpaHandle != null) handleToApp[vpaHandle.lowercase()]?.let { return it }
        for ((w, app) in appWords) if (Regex("(?<![a-z])" + Regex.escape(w) + "(?![a-z])").containsMatchIn(norm)) return app
        return null
    }

    private fun titleCase(s: String): String =
        s.trim().split(Regex("\\s+")).joinToString(" ") { w ->
            if (w.length <= 3 && w.all { it.isUpperCase() }) w
            else w.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }

    private fun cleanName(raw: String): String? {
        var s = raw.trim().trimEnd('.', '-', '_', '\'')
        if (s.contains('@')) {
            val user = s.substringBefore('@')
            s = user.replace(Regex("[._\\-]"), " ").replace(Regex("\\d"), " ").trim()
            if (s.length < 2) {
                val digits = user.filter { it.isDigit() }
                return if (digits.length >= 4) "UPI ••" + digits.takeLast(4) else null
            }
        }
        s = s.replace(Regex("""(?i)\b(mr|mrs|ms|shri|smt)\.?\s+"""), "")
        s = s.replace(Regex("\\s+"), " ").trim()
        val low = s.lowercase(Locale.ROOT)
        if (s.length < 2 || low in reject) return null
        val firstWord = low.substringBefore(' ')
        if (firstWord in reject) return null
        if (low.contains("bank") || low.contains("a/c") || low.contains("xx") || low.contains("card")) return null
        if (s.count { it.isDigit() } > 3) return null
        return titleCase(s.take(26))
    }

    fun resolve(body: String, norm: String, type: TxnType?): Resolution {
        val vpa = vpaRx.find(body)
        val handle = vpa?.groupValues?.get(2)
        val via = detectVia(norm, handle)

        fun firstValid(rx: Regex): String? =
            rx.findAll(body).map { it.groupValues[1] }.mapNotNull { cleanName(it) }.firstOrNull()

        val cp: String? = (vpa?.value?.let { cleanName(it) }) ?: when (type) {
            TxnType.CREDIT -> firstValid(fromRx) ?: firstValid(infoRx)
            TxnType.DEBIT, null -> firstValid(toRx) ?: firstValid(atRx) ?: firstValid(infoRx)
        }

        val knownM = matchKnown(norm, skipWallets = type == TxnType.CREDIT || cp != null)
        val merchant = when {
            knownM != null -> knownM
            cp != null -> genericMerchant(
                cp,
                if (vpa != null || type == TxnType.CREDIT || norm.contains("trf") || norm.contains("transfer") || norm.contains("upi")) "Transfer" else "Shopping",
            )
            type == TxnType.CREDIT -> Merchant("credit", "Money Received", 0xFF16A34A, "Transfer")
            else -> Merchant("payment", "Payment", 0xFF757575, "Other")
        }
        return Resolution(merchant, cp, via)
    }
}
