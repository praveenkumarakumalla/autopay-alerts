package com.autopay.alerts.voice

import java.util.Locale

/** Spoken forms so TTS pronounces bank / app names, acronyms and amounts correctly. */
object Pron {

    private val enMap = mapOf(
        "HDFC" to "H D F C", "SBI" to "S B I", "ICICI" to "I C I C I", "IOB" to "I O B", "BOB" to "Bank of Baroda",
        "PNB" to "P N B", "BOI" to "Bank of India", "IDFC" to "I D F C", "IDBI" to "I D B I", "UCO" to "U C O",
        "AU" to "A U", "RBL" to "R B L", "SIB" to "South Indian Bank", "KVB" to "K V B", "KBL" to "Karnataka Bank",
        "CBI" to "Central Bank", "SC" to "Standard Chartered", "DBS" to "D B S", "HSBC" to "H S B C",
        "IPPB" to "India Post Payments Bank", "AIRTEL PB" to "Airtel Payments Bank", "PAYTM PB" to "Paytm Payments Bank",
        "AXIS" to "Axis", "KOTAK" to "Kotak", "FEDERAL" to "Federal", "CANARA" to "Canara", "UNION" to "Union Bank",
        "YES" to "Yes Bank", "INDUSIND" to "IndusInd", "INDIAN" to "Indian Bank", "MOBIKWIK" to "MobiKwik",
        "PAYTM" to "Paytm", "AMAZON PAY" to "Amazon Pay", "LIC" to "L I C", "EMI" to "E M I", "UPI" to "U P I",
        "SIP / Mutual Fund" to "S I P", "IRCTC" to "I R C T C", "BSNL" to "B S N L", "KFC" to "K F C", "ATM" to "A T M",
        "ZEE5" to "Zee Five", "JioHotstar" to "Jio Hotstar", "SonyLIV" to "Sony Liv", "CRED" to "Cred",
    )

    private val teMap = mapOf(
        "HDFC" to "హెచ్ డి ఎఫ్ సి", "SBI" to "ఎస్ బి ఐ", "ICICI" to "ఐ సి ఐ సి ఐ", "IOB" to "ఐ ఓ బి",
        "BOB" to "బ్యాంక్ ఆఫ్ బరోడా", "PNB" to "పి ఎన్ బి", "BOI" to "బ్యాంక్ ఆఫ్ ఇండియా", "IDFC" to "ఐ డి ఎఫ్ సి",
        "IDBI" to "ఐ డి బి ఐ", "AXIS" to "యాక్సిస్", "KOTAK" to "కోటక్", "FEDERAL" to "ఫెడరల్", "CANARA" to "కెనరా",
        "UNION" to "యూనియన్ బ్యాంక్", "YES" to "యెస్ బ్యాంక్", "INDUSIND" to "ఇండస్ఇండ్", "INDIAN" to "ఇండియన్ బ్యాంక్",
        "UCO" to "యూకో", "RBL" to "ఆర్ బి ఎల్", "KVB" to "కె వి బి", "SIB" to "సౌత్ ఇండియన్ బ్యాంక్", "AU" to "ఏ యూ",
        "CBI" to "సెంట్రల్ బ్యాంక్", "HSBC" to "హెచ్ ఎస్ బి సి", "IPPB" to "ఇండియా పోస్ట్ బ్యాంక్",
        "MOBIKWIK" to "మొబిక్విక్", "MobiKwik" to "మొబిక్విక్", "PAYTM" to "పేటీఎం", "Paytm" to "పేటీఎం",
        "AMAZON PAY" to "అమెజాన్ పే", "Amazon Pay" to "అమెజాన్ పే", "Google Pay" to "గూగుల్ పే", "PhonePe" to "ఫోన్‌పే",
        "BHIM" to "భీమ్", "CRED" to "క్రెడ్", "Netflix" to "నెట్‌ఫ్లిక్స్", "Spotify" to "స్పాటిఫై",
        "YouTube Premium" to "యూట్యూబ్ ప్రీమియం", "Amazon Prime" to "అమెజాన్ ప్రైమ్", "JioHotstar" to "జియో హాట్‌స్టార్",
        "SonyLIV" to "సోనీ లివ్", "ZEE5" to "జీ ఫైవ్", "aha" to "ఆహా", "Amazon" to "అమెజాన్", "Flipkart" to "ఫ్లిప్‌కార్ట్",
        "Myntra" to "మింత్రా", "Meesho" to "మీషో", "Zomato" to "జొమాటో", "Swiggy" to "స్విగ్గీ", "Blinkit" to "బ్లింకిట్",
        "Zepto" to "జెప్టో", "BigBasket" to "బిగ్ బాస్కెట్", "DMart" to "డీమార్ట్", "Uber" to "ఉబర్", "Ola" to "ఓలా",
        "Rapido" to "ర్యాపిడో", "IRCTC" to "ఐ ఆర్ సి టి సి", "Airtel" to "ఎయిర్‌టెల్", "Jio" to "జియో",
        "BSNL" to "బి ఎస్ ఎన్ ఎల్", "LIC" to "ఎల్ ఐ సి", "Loan EMI" to "లోన్ ఈ ఎం ఐ", "Electricity Bill" to "కరెంట్ బిల్",
        "Credit Card Bill" to "క్రెడిట్ కార్డ్ బిల్", "Auto Debit" to "ఆటో డెబిట్", "Salary" to "జీతం",
        "SIP / Mutual Fund" to "ఎస్ ఐ పి", "Insurance" to "ఇన్సూరెన్స్", "Fuel" to "పెట్రోల్", "ATM Withdrawal" to "ఏటీఎం",
        "Payment" to "పేమెంట్", "Money Received" to "డబ్బు", "Groww" to "గ్రో", "Zerodha" to "జెరోధా",
    )

    private val hiMap = mapOf(
        "HDFC" to "एच डी एफ सी", "SBI" to "एस बी आई", "ICICI" to "आई सी आई सी आई", "IOB" to "आई ओ बी",
        "BOB" to "बैंक ऑफ़ बड़ौदा", "PNB" to "पी एन बी", "LIC" to "एल आई सी", "Netflix" to "नेटफ्लिक्स",
        "Zomato" to "ज़ोमैटो", "Swiggy" to "स्विगी", "PhonePe" to "फ़ोनपे", "Google Pay" to "गूगल पे", "Paytm" to "पेटीएम",
    )

    fun name(lang: String, s: String): String {
        val m = when (lang) { "te" -> teMap; "hi" -> hiMap; else -> enMap }
        m[s]?.let { return it }
        m[s.uppercase(Locale.ROOT)]?.let { return it }
        if (lang == "en") {
            // Spell out short all-caps acronyms: "ACT" -> "A C T"
            if (s.length in 2..5 && s.all { it.isUpperCase() }) return s.toCharArray().joinToString(" ")
        }
        return s
    }

    // ---------- English amount in words (Indian system) ----------
    private val ones = arrayOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val tens = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

    private fun below100(n: Int): String = if (n < 20) ones[n] else tens[n / 10] + if (n % 10 != 0) " " + ones[n % 10] else ""
    private fun below1000(n: Int): String {
        val h = n / 100; val r = n % 100
        return when {
            h == 0 -> below100(r)
            r == 0 -> ones[h] + " hundred"
            else -> ones[h] + " hundred " + below100(r)
        }
    }

    fun enWords(n: Long): String {
        if (n == 0L) return "zero"
        var x = n
        val parts = ArrayList<String>()
        val crore = x / 10_000_000; x %= 10_000_000
        val lakh = x / 100_000; x %= 100_000
        val thousand = x / 1000; x %= 1000
        if (crore > 0) parts += enWords(crore) + " crore"
        if (lakh > 0) parts += below100(lakh.toInt()) + " lakh"
        if (thousand > 0) parts += below100(thousand.toInt()) + " thousand"
        if (x > 0) parts += below1000(x.toInt())
        return parts.joinToString(" ")
    }

    /** "1247.50" -> "one thousand two hundred forty seven rupees and fifty paise" */
    fun amount(lang: String, v: Double): String {
        val rupees = v.toLong()
        val paise = Math.round((v - rupees) * 100).toInt()
        return when (lang) {
            "en" -> {
                val r = enWords(rupees) + (if (rupees == 1L) " rupee" else " rupees")
                if (paise > 0) r + " and " + below100(paise) + " paise" else r
            }
            "te" -> "$rupees రూపాయలు" + if (paise > 0) " $paise పైసలు" else ""
            else -> "$rupees रुपये" + if (paise > 0) " $paise पैसे" else ""
        }
    }
}
