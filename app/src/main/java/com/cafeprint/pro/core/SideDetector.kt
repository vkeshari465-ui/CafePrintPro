package com.cafeprint.pro.core

/** Guesses which OCR text is the back of an ID card. The text is never stored. */
object SideDetector {
    private val backWords = listOf("address", "पता", "s/o", "c/o", "d/o", "w/o", "आत्मज", "pin code")
    private val frontWords = listOf("dob", "date of birth", "year of birth", "जन्म", "male", "पुरुष", "महिला",
        "name", "father", "income tax", "licence", "elector")
    private val pin = Regex("(?<!\\d)[1-9]\\d{5}(?!\\d)")

    fun backScore(text: String): Int {
        val t = text.lowercase()
        var score = backWords.count { it in t } * 3 - frontWords.count { it in t } * 2
        if (pin.containsMatchIn(t)) score += 2
        return score
    }

    /** True when the second text looks more like a front than the first one does. */
    fun shouldSwap(first: String, second: String) = backScore(first) > backScore(second)
}
