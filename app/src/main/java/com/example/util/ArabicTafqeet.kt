package com.example.util

object ArabicTafqeet {

    private val ones = arrayOf(
        "", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة",
        "عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر", "خمسة عشر",
        "ستة عشر", "سبعة عشر", "ثمانية عشر", "تسعة عشر"
    )

    private val tens = arrayOf(
        "", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"
    )

    private val hundreds = arrayOf(
        "", "مائة", "مائتان", "ثلاثمائة", "أربعمائة", "خمسمائة", "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة"
    )

    fun convertNumberToWords(amount: Long): String {
        if (amount == 0L) return "صفر"
        if (amount < 0L) return "سالب " + convertNumberToWords(-amount)

        var n = amount
        val parts = mutableListOf<String>()

        val billions = n / 1_000_000_000L
        if (billions > 0) {
            parts.add(formatGroup(billions, "مليار", "ملياران", "مليارات", "مليار"))
            n %= 1_000_000_000L
        }

        val millions = n / 1_000_000L
        if (millions > 0) {
            parts.add(formatGroup(millions, "مليون", "مليونان", "ملايين", "مليون"))
            n %= 1_000_000L
        }

        val thousands = n / 1_000L
        if (thousands > 0) {
            parts.add(formatGroup(thousands, "ألف", "ألفان", "آلاف", "ألف"))
            n %= 1_000L
        }

        if (n > 0) {
            parts.add(formatHundreds(n.toInt()))
        }

        return parts.filter { it.isNotBlank() }.joinToString(" و")
    }

    private fun formatGroup(number: Long, singular: String, dual: String, plural: String, accusative: String): String {
        return when (number) {
            1L -> singular
            2L -> dual
            in 3L..10L -> "${formatHundreds(number.toInt())} $plural"
            else -> "${formatHundreds(number.toInt())} $accusative"
        }
    }

    private fun formatHundreds(number: Int): String {
        val h = number / 100
        val rem = number % 100

        val parts = mutableListOf<String>()
        if (h > 0) {
            parts.add(hundreds[h])
        }

        if (rem in 1..19) {
            parts.add(ones[rem])
        } else if (rem >= 20) {
            val u = rem % 10
            val t = rem / 10
            if (u > 0) {
                parts.add("${ones[u]} و${tens[t]}")
            } else {
                parts.add(tens[t])
            }
        }

        return parts.joinToString(" و")
    }

    fun tafqeet(amount: Double, currencyName: String): String {
        if (amount <= 0.0) return ""
        val rawInt = amount.toLong()
        val roundedCents = kotlin.math.round((amount - rawInt) * 100.0).toLong()
        val integerPart = if (roundedCents >= 100L) rawInt + (roundedCents / 100L) else rawInt
        val decimalPart = roundedCents % 100L

        val intWords = convertNumberToWords(integerPart)
        val result = StringBuilder("فقط ").append(intWords).append(" ").append(currencyName)

        if (decimalPart > 0) {
            val decWords = convertNumberToWords(decimalPart)
            result.append(" و").append(decWords).append(" هللة / فلس")
        }

        result.append(" لا غير")
        return result.toString()
    }
}
