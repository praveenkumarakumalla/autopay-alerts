package com.autopay.alerts.data

object BankRegistry {

    val UNKNOWN = Bank("OTHER", "Other Bank", "BANK", 0xFF607D8B)

    private class Entry(val bank: Bank, val senderKeys: List<String>, val bodyKeys: List<String>)

    // Order matters: more specific names first (e.g. "state bank of india" before "bank of india").
    private val entries = listOf(
        Entry(Bank("HDFC", "HDFC Bank", "HDFC", 0xFF004C8F), listOf("HDFCBK", "HDFCBN", "HDFCCC", "HDFC"), listOf("hdfc bank", "hdfc")),
        Entry(Bank("SBI", "State Bank of India", "SBI", 0xFF22409A), listOf("SBIINB", "SBIPSG", "SBMSMS", "ATMSBI", "CBSSBI", "SBIUPI", "SBICRD", "SBYONO", "SBIBNK", "SBISMS", "SBIPAY"), listOf("state bank of india", "sbi ")),
        Entry(Bank("ICICI", "ICICI Bank", "ICICI", 0xFFB02A30), listOf("ICICIB", "ICICIT", "ICICIO", "ICICI"), listOf("icici bank", "icici")),
        Entry(Bank("AXIS", "Axis Bank", "AXIS", 0xFF97144D), listOf("AXISBK", "AXISMR", "AXISCC", "AXISB"), listOf("axis bank")),
        Entry(Bank("KOTAK", "Kotak Mahindra Bank", "KOTAK", 0xFFED1C24), listOf("KOTAKB", "KOTAK", "KMBANK"), listOf("kotak")),
        Entry(Bank("UNION", "Union Bank of India", "UNION", 0xFFE31E24), listOf("UNIONB", "UBOIIN", "UBISMS", "UNIONBK"), listOf("union bank")),
        Entry(Bank("BOB", "Bank of Baroda", "BOB", 0xFFF26522), listOf("BOBTXN", "BOBSMS", "BARODA", "BOBCRD", "BOBCARD", "BOBFIN"), listOf("bank of baroda", "baroda")),
        Entry(Bank("IOB", "Indian Overseas Bank", "IOB", 0xFF0B4EA2), listOf("IOBCHN", "IOBBNK", "IOBSMS", "IOBANK"), listOf("indian overseas", "iob ")),
        Entry(Bank("FEDERAL", "Federal Bank", "FEDERAL", 0xFFE89F00), listOf("FEDBNK", "FEDFIB", "FEDERL", "FEDSMS"), listOf("federal bank")),
        Entry(Bank("PNB", "Punjab National Bank", "PNB", 0xFFA6192E), listOf("PNBSMS", "PUNBNK", "PNBBNK"), listOf("punjab national", "pnb ")),
        Entry(Bank("CANARA", "Canara Bank", "CANARA", 0xFF0091D5), listOf("CANBNK", "CNRBNK", "CANARA"), listOf("canara")),
        Entry(Bank("BOI", "Bank of India", "BOI", 0xFFF58220), listOf("BOIIND", "BOISMS", "BOIBNK"), listOf("bank of india")),
        Entry(Bank("YES", "Yes Bank", "YES", 0xFF0060AA), listOf("YESBNK", "YESBK"), listOf("yes bank")),
        Entry(Bank("IDFC", "IDFC First Bank", "IDFC", 0xFF9C1D26), listOf("IDFCFB", "IDFCBK", "IDFC"), listOf("idfc")),
        Entry(Bank("INDUSIND", "IndusInd Bank", "INDUSIND", 0xFF8B1E3F), listOf("INDUSB", "INDUSL", "IBLBNK"), listOf("indusind")),
        Entry(Bank("IDBI", "IDBI Bank", "IDBI", 0xFF00836C), listOf("IDBIBK", "IDBI"), listOf("idbi")),
        Entry(Bank("INDIAN", "Indian Bank", "INDIAN", 0xFF1B3F8B), listOf("INDBNK", "INDIAN"), listOf("indian bank")),
        Entry(Bank("CENTRAL", "Central Bank of India", "CBI", 0xFFD71920), listOf("CENTBK", "CBOI"), listOf("central bank")),
        Entry(Bank("UCO", "UCO Bank", "UCO", 0xFF005BAA), listOf("UCOBNK", "UCOBK"), listOf("uco bank")),
        Entry(Bank("AU", "AU Small Finance Bank", "AU", 0xFF6D2077), listOf("AUBANK", "AUSFB"), listOf("au small finance", "au bank")),
        Entry(Bank("RBL", "RBL Bank", "RBL", 0xFF21409A), listOf("RBLBNK", "RBLCRD"), listOf("rbl bank")),
        Entry(Bank("SIB", "South Indian Bank", "SIB", 0xFF9E1B32), listOf("SIBSMS", "SIBANK"), listOf("south indian bank")),
        Entry(Bank("KVB", "Karur Vysya Bank", "KVB", 0xFF006A4E), listOf("KVBANK", "KVBSMS"), listOf("karur vysya")),
        Entry(Bank("KBL", "Karnataka Bank", "KBL", 0xFF7B1FA2), listOf("KBLBNK", "KTKBNK"), listOf("karnataka bank")),
        Entry(Bank("CITI", "Citibank", "CITI", 0xFF056DAE), listOf("CITIBK", "CITIBA"), listOf("citibank")),
        Entry(Bank("HSBC", "HSBC", "HSBC", 0xFFDB0011), listOf("HSBCIN", "HSBCBK"), listOf("hsbc")),
        Entry(Bank("SCB", "Standard Chartered", "SC", 0xFF0072AA), listOf("SCBANK", "STANCB"), listOf("standard chartered")),
        Entry(Bank("DBS", "DBS Bank", "DBS", 0xFFE4002B), listOf("DBSBNK", "DIGIBK"), listOf("dbs bank")),
        Entry(Bank("AIRTELPB", "Airtel Payments Bank", "AIRTEL PB", 0xFFE40000), listOf("AIRBNK", "AIRPBK"), listOf("airtel payments bank")),
        Entry(Bank("PAYTMPB", "Paytm Payments Bank", "PAYTM PB", 0xFF00BAF2), listOf("PAYTMB", "PYTMBK"), listOf("paytm payments bank")),
        Entry(Bank("IPPB", "India Post Payments Bank", "IPPB", 0xFFD32F2F), listOf("IPBMSG", "IPPBNK"), listOf("india post payments")),
        Entry(Bank("MOBIKWIK", "MobiKwik Wallet", "MOBIKWIK", 0xFF1E88E5), listOf("MOBIKW", "MBKWIK"), emptyList()),
        Entry(Bank("PAYTM", "Paytm Wallet", "PAYTM", 0xFF00BAF2), listOf("IPAYTM", "PAYTM"), emptyList()),
        Entry(Bank("AMAZONPAY", "Amazon Pay", "AMAZON PAY", 0xFFFF9900), listOf("AMAZON", "AMZPAY"), emptyList()),
        Entry(Bank("JUPITER", "Jupiter", "JUPITER", 0xFFFF6A3D), listOf("JUPITR", "JTEDGE"), emptyList()),
        Entry(Bank("CRED", "CRED", "CRED", 0xFF1C1C1C), listOf("CREDIN", "CREDCL", "CREDPY", "DREAMP"), emptyList()),
        Entry(Bank("PHONEPE", "PhonePe", "PHONEPE", 0xFF5F259F), listOf("PHONPE", "PHNPAY"), emptyList()),
        Entry(Bank("GPAY", "Google Pay", "GPAY", 0xFF1A73E8), listOf("GOOGPY", "GPAYIN"), emptyList()),
        Entry(Bank("FREECHARGE", "Freecharge", "FREECHARGE", 0xFFF26B21), listOf("FCHRGE", "FRCHRG"), emptyList()),
        Entry(Bank("FI", "Fi Money", "FI", 0xFF00B899), listOf("FIMONY", "EPIFI"), emptyList()),
        Entry(Bank("BANDHAN", "Bandhan Bank", "BANDHAN", 0xFFE31837), listOf("BANDHN", "BNDHAN"), listOf("bandhan bank")),
        Entry(Bank("EQUITAS", "Equitas SFB", "EQUITAS", 0xFF2E3192), listOf("EQUTAS", "EQTSFB"), listOf("equitas")),
        Entry(Bank("UJJIVAN", "Ujjivan SFB", "UJJIVAN", 0xFF00A0DF), listOf("UJJIVN", "UJJSFB"), listOf("ujjivan")),
        Entry(Bank("TMB", "Tamilnad Mercantile Bank", "TMB", 0xFF0D47A1), listOf("TMBANK", "TMBSMS"), listOf("tamilnad mercantile")),
        Entry(Bank("CUB", "City Union Bank", "CUB", 0xFF6A1B9A), listOf("CUBANK", "CUBSMS"), listOf("city union bank")),
        Entry(Bank("APGVB", "AP Grameena Vikas Bank", "APGVB", 0xFF2E7D32), listOf("APGVBK", "APGVBN"), listOf("grameena vikas")),
        Entry(Bank("PSB", "Punjab & Sind Bank", "PSB", 0xFF1B5E20), listOf("PSBANK", "PSBSMS"), listOf("punjab & sind")),
        Entry(Bank("BOM", "Bank of Maharashtra", "BOM", 0xFF00529B), listOf("MAHABK", "BOMSMS"), listOf("bank of maharashtra")),
        Entry(Bank("SLICE", "slice", "SLICE", 0xFF6E3BFF), listOf("SLICEIT", "SLCEIT"), emptyList()),
        Entry(Bank("ONECARD", "OneCard", "ONECARD", 0xFF222222), listOf("ONECRD", "OCARD"), emptyList()),
    )

    private val byCode = entries.associate { it.bank.code to it.bank }

    fun byCode(code: String): Bank? = byCode[code]

    fun senderToken(sender: String): String =
        sender.uppercase().split('-', ' ', '_').filter { it.isNotBlank() }.maxByOrNull { it.length } ?: sender.uppercase()

    fun isPhoneNumber(sender: String): Boolean {
        val s = sender.replace(" ", "").replace("-", "")
        return s.matches(Regex("""^\+?\d{7,15}$"""))
    }

    fun detectBySender(sender: String): Bank? {
        if (isPhoneNumber(sender)) return null
        val up = sender.uppercase()
        for (e in entries) if (e.senderKeys.any { up.contains(it) }) return e.bank
        return null
    }

    fun detect(sender: String, body: String): Bank? {
        detectBySender(sender)?.let { return it }
        val low = " " + body.lowercase() + " "
        for (e in entries) if (e.bodyKeys.any { low.contains(it) }) return e.bank
        return null
    }

    /** A bank for an unrecognised but alphanumeric sender (e.g. a new bank or card issuer). */
    fun fromSender(sender: String): Bank {
        if (isPhoneNumber(sender)) return UNKNOWN
        val token = senderToken(sender).filter { it.isLetterOrDigit() }
        if (token.length < 3) return UNKNOWN
        val palette = listOf(0xFF3949AB, 0xFF00897B, 0xFF8E24AA, 0xFF6D4C41, 0xFF546E7A, 0xFFC2185B, 0xFF1E88E5)
        val color = palette[(token.hashCode() and 0x7fffffff) % palette.size]
        return Bank("S_$token", token, token.take(8), color)
    }
}
