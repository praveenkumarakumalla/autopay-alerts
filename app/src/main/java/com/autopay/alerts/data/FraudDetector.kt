package com.autopay.alerts.data

object FraudDetector {

    private val urlRx = Regex("""(?i)\b((?:https?://|www\.)\S+|[a-z0-9][a-z0-9\-]{1,40}\.(?:ly|in|com|co|xyz|top|info|link|online|site|club|net|org|me|io|app|live|shop|cc|tk|ml|ga|cf|gq|buzz|icu|vip|gl|gd|to|ws|click|page|cfd|sbs|lat)(?:/\S*)?)""")
    private val shorteners = listOf("bit.ly", "tinyurl", "cutt.ly", "is.gd", "t.ly", "rb.gy", "shorturl", "goo.gl", "t.co", "ow.ly", "tiny.cc", "s.id", "v.gd", "wa.me", "bit.do", "rebrand.ly", "i8.ae", "u.to")
    // Matched against the link's host: exact host or a sub-domain of it.
    private val trusted = listOf(
        "gov.in", "nic.in", "npci.org.in", "rbi.org.in", "hdfcbank.com", "hdfc.bank.in", "onlinesbi.sbi", "sbi.co.in", "sbi.bank.in",
        "icicibank.com", "icici.bank.in", "axisbank.com", "axis.bank.in", "kotak.com", "bankofbaroda.in", "bankofbaroda.com", "iob.in",
        "federalbank.co.in", "pnbindia.in", "canarabank.com", "unionbankofindia.co.in", "amazon.in", "flipkart.com", "paytm.com",
        "phonepe.com", "google.com", "mobikwik.com", "irctc.co.in", "airtel.in", "jio.com", "myvi.in", "bsnl.co.in",
        "licindia.in", "bank.in", "hdfcbk.io", "kotak.bank.in", "yesbank.in", "idfcfirstbank.com",
    )

    private fun hostOf(link: String): String =
        link.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .substringBefore('/').substringBefore('?').substringBefore(':')

    fun allTrusted(links: List<String>) = links.all { isTrusted(it) }

    private fun isTrusted(link: String): Boolean {
        val h = hostOf(link)
        return trusted.any { h == it || h.endsWith(".$it") }
    }

    private class Rule(val rx: Regex, val points: Int, val reason: String)

    private val rules = listOf(
        Rule(Regex("""(?i)\bkyc\b.{0,40}(update|expire|pending|block|suspend|complete|verify)|(update|complete|verify).{0,20}\bkyc\b"""), 3, "KYC update request"),
        Rule(Regex("""(?i)\b(pan|aadhaar|aadhar)\b.{0,30}(update|link|verify|block|expire)"""), 3, "PAN / Aadhaar update request"),
        Rule(Regex("""(?i)(account|a/c|card|wallet|sim|netbanking|yono).{0,30}(will be |has been |is )?(blocked|suspended|deactivated|frozen|closed|disabled)"""), 3, "Threatens account block"),
        Rule(Regex("""(?i)(electricity|power|light).{0,40}(disconnect|cut|cutoff|cut off)"""), 3, "Electricity disconnection threat"),
        Rule(Regex("""(?i)(lottery|you have won|you won|lucky draw|kbc|jackpot|winner)"""), 3, "Lottery / prize claim"),
        Rule(Regex("""(?i)(claim|redeem).{0,25}(prize|reward|gift|refund|points|cashback)"""), 2, "Claim reward / refund"),
        Rule(Regex("""(?i)(share|tell|send).{0,15}\botp\b"""), 3, "Asks to share OTP"),
        Rule(Regex("""(?i)\.apk\b|install.{0,20}app|anydesk|teamviewer|quicksupport|rustdesk"""), 3, "Asks to install app / remote access"),
        Rule(Regex("""(?i)(part[- ]?time|work from home|daily income|earn rs|earn ₹|earn upto|telegram|task based)"""), 3, "Job / earning scam pattern"),
        Rule(Regex("""(?i)\b(e-?challan|challan|traffic (violation|fine)|rto fine|pending fine)\b"""), 2, "Traffic challan payment"),
        Rule(Regex("""(?i)(customs|parcel|courier|shipment|delivery).{0,40}(held|pending|failed|fee|charge|address)"""), 3, "Fake parcel / customs fee"),
        Rule(Regex("""(?i)(income tax|it dept|tax) refund"""), 3, "Tax refund bait"),
        Rule(Regex("""(?i)(reward points|points).{0,30}(expire|expiring|lapse)"""), 2, "Reward points expiry bait"),
        Rule(Regex("""(?i)(pre-?approved|instant) loan|loan (approved|sanctioned)"""), 1, "Instant loan offer"),
        Rule(Regex("""(?i)\b(urgent|immediately|within 24 ?hrs|today itself|last date today|act now|tonight|court action|legal action|penalty)\b"""), 1, "Creates urgency"),
        Rule(Regex("""(?i)(call|contact|whatsapp|reach)\D{0,20}(\+?91[\s-]?)?[6-9]\d{9}\b"""), 2, "Asks to call a personal number"),
        Rule(Regex("""(?i)\b(click|tap|visit|open)\b.{0,20}(link|here|below|now)"""), 1, "Asks to click a link"),
        Rule(Regex("""(?i)\b(verify|update|confirm)\b.{0,25}(details|account|information|card)"""), 2, "Asks to verify details"),
        Rule(Regex("""(?i)(dear user|dear customer).{0,60}(blocked|suspend|kyc|expire)"""), 1, "Generic threatening greeting"),
    )

    fun extractLinks(body: String): List<String> = urlRx.findAll(body).map { it.value.trimEnd('.', ',', ')') }
        .filter { link ->
            val l = link.lowercase()
            !(l.matches(Regex("""^\d+(\.\d+)+$"""))) && !l.startsWith("rs.") && !l.startsWith("a/c")
        }.distinct().toList()

    fun analyze(id: Long, sender: String, body: String, date: Long): FraudAlert? {
        if (body.length < 12) return null
        var score = 0
        val reasons = ArrayList<String>()
        val links = extractLinks(body)
        val low = body.lowercase()

        for (r in rules) if (r.rx.containsMatchIn(body)) { score += r.points; reasons += r.reason }

        if (links.isNotEmpty()) {
            val allTrusted = links.all { isTrusted(it) }
            val shortened = links.any { l -> val h = hostOf(l); shorteners.any { h == it || h.startsWith(it) } }
            if (allTrusted) {
                score -= 3
            } else {
                score += 2
                reasons += "Contains link"
                if (shortened) { score += 2; reasons += "Shortened / hidden link" }
                if (links.any { it.lowercase().matches(Regex(""".*\.(xyz|top|tk|ml|ga|cf|gq|buzz|icu|vip|cfd|sbs|lat|click)(/.*)?$""")) }) {
                    score += 2; reasons += "Suspicious domain"
                }
            }
        }

        val isPhone = BankRegistry.isPhoneNumber(sender)
        // Fake "money credited / balance" claims from a sender that is not a verified bank or wallet
        if (BankRegistry.detectBySender(sender) == null &&
            Regex("""(?i)(credited|deposited|received|debited|avl\.? ?bal|available balance)""").containsMatchIn(body) &&
            Regex("""(?i)(rs\.?|inr|₹)\s*[0-9]""").containsMatchIn(body)
        ) {
            score += 3; reasons += "Money message NOT from a verified bank"
            if (Regex("""(?i)(lakh|lac|crore|[0-9]{2},[0-9]{2},[0-9]{3})""").containsMatchIn(body)) { score += 2; reasons += "Unusually large amount" }
        }
        if (isPhone && (links.isNotEmpty() || score >= 2)) { score += 2; reasons += "Sent from a personal number" }
        if (!isPhone && BankRegistry.detectBySender(sender) != null && links.isEmpty()) score -= 2
        if (low.contains("never share") || low.contains("do not share") || low.contains("don't share")) score -= 2

        if (score < 4 || reasons.isEmpty()) return null
        val level = when {
            score >= 7 -> "HIGH"
            score >= 5 -> "MEDIUM"
            else -> "LOW"
        }
        return FraudAlert(id, date, sender, body, score, level, reasons.distinct(), links)
    }
}
