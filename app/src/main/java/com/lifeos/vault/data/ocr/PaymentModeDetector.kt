package com.lifeos.vault.data.ocr

import java.util.Locale

object PaymentModeDetector {

    fun detectPaymentMode(rawText: String, fallback: String = "UPI"): String {
        val t = rawText.lowercase(Locale.ROOT)
        if (t.isBlank()) return fallback

        val cardHits = listOf(
            "visa", "mastercard", "rupay", "amex", "debit card", "credit card",
            "card ending", "pos ", "swipe", "contactless", "tap & pay", "xxxx"
        ).count { t.contains(it) }

        val bankHits = listOf(
            "neft", "rtgs", "imps", "cheque", "chq", "bank transfer",
            "netbanking", "net banking", "a/c", "account no", "ifsc", "nach", "ecs"
        ).count { t.contains(it) }

        val cashHits = listOf(
            "cash", "cash paid", "cash tendered", "change due", "cod",
            "cash on delivery", "nakad", "counter cash"
        ).count { t.contains(it) }

        val upiHits = listOf(
            "upi", "gpay", "google pay", "phonepe", "paytm", "bhim",
            "vpa", "@ok", "@ybl", "@ibl", "@axl", "@paytm", "qr pay"
        ).count { t.contains(it) }

        val best = maxOf(cardHits, bankHits, cashHits, upiHits)
        if (best == 0) return fallback

        return when (best) {
            cardHits -> "CARD"
            bankHits -> "BANK"
            cashHits -> "CASH"
            else -> "UPI"
        }
    }

    fun detectCategory(rawText: String, isFinancialBill: Boolean): String {
        val t = rawText.lowercase(Locale.ROOT)
        return when {
            listOf("petrol", "diesel", "fuel", "hpcl", "bpcl", "iocl", "shell", "litre").any { t.contains(it) } -> "FUEL"
            listOf("pharmacy", "chemist", "medicine", "tablet", "capsule", "hospital", "clinic", "rx").any { t.contains(it) } -> "MEDICINE"
            listOf("emi", "loan", "instalment", "installment", "subscription", "netflix", "spotify", "prime").any { t.contains(it) } -> "EMI"
            listOf("udhar", "lent", "borrowed", "split", "owe", "due from").any { t.contains(it) } -> "UDHAR"
            listOf("warranty", "serial", "imei", "guarantee", "model no").any { t.contains(it) } -> "BILL"
            listOf("salary", "credited", "income", "refund", "cashback").any { t.contains(it) } -> "INCOME"
            isFinancialBill -> "BILL"
            else -> "EXPENSE"
        }
    }

    fun detectExpiryDays(rawText: String): String {
        val t = rawText.lowercase(Locale.ROOT)
        val yrMatch = Regex("""(\d+)\s*(?:year|yr)s?\s*warranty""").find(t)
        if (yrMatch != null) {
            val yrs = yrMatch.groupValues[1].toIntOrNull() ?: 1
            return (yrs * 365).toString()
        }
        val moMatch = Regex("""(\d+)\s*(?:month|mo)s?\s*(?:warranty|validity|expiry)""").find(t)
        if (moMatch != null) {
            val mos = moMatch.groupValues[1].toIntOrNull() ?: 1
            return (mos * 30).toString()
        }
        return ""
    }

    fun detectTaxDeductible(rawText: String): Boolean {
        val t = rawText.lowercase(Locale.ROOT)
        return listOf("80c", "80d", "lic", "insurance", "mediclaim", "tuition", "gstin", "tax invoice", "nps", "ppf").any { t.contains(it) }
    }

    fun extractOrderItems(rawText: String): String {
        val items = mutableListOf<String>()
        val linePattern = Regex("""^([A-Za-z][A-Za-z0-9\s\-]{2,22})\s+(?:₹|rs\.?|inr)?\s*(\d{2,6}(?:\.\d{1,2})?)$""", RegexOption.IGNORE_CASE)
        val ignoreWords = setOf("total", "subtotal", "grand total", "tax", "cgst", "sgst", "igst", "discount", "round off", "amount", "balance", "cash", "change")
        for (line in rawText.lines()) {
            val trimmed = line.trim()
            val m = linePattern.find(trimmed) ?: continue
            val name = m.groupValues[1].trim()
            val price = m.groupValues[2].trim()
            if (name.lowercase(Locale.ROOT) !in ignoreWords) {
                items.add("$name:$price")
            }
            if (items.size >= 5) break
        }
        return items.joinToString(", ")
    }
}
