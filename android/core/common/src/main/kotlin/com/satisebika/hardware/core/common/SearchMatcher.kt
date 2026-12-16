package com.satisebika.hardware.core.common

import java.text.Normalizer

/**
 * On-device, typo-tolerant search for Bengali and English.
 *
 * Bengali spelling varies a lot in everyday typing (ী/ি, ূ/ু, শ/ষ/স, ণ/ন, য/জ, য়/য, hasanta),
 * so both the query and the product text are folded to one spelling before matching.
 */
object SearchMatcher {

    private val bengaliFolds: Map<Char, Char> = mapOf(
        'ী' to 'ি', // ী -> ি
        'ূ' to 'ু', // ূ -> ু
        'ণ' to 'ন', // ণ -> ন
        'শ' to 'স', // শ -> স
        'ষ' to 'স', // ষ -> স
        'য' to 'জ', // য -> জ
        'ড়' to 'র', // ড় -> র
        'ঢ়' to 'র', // ঢ় -> র
        'ৎ' to 'ত', // ৎ -> ত
        'ঈ' to 'ই', // ঈ -> ই
        'ঊ' to 'উ', // ঊ -> উ
    )

    /** Dropped entirely: nukta, hasanta, chandrabindu, zero-width joiners. */
    private val bengaliDrops: Set<Char> = setOf('়', '্', 'ঁ', '‌', '‍')

    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            when {
                ch in bengaliDrops -> Unit
                ch in '০'..'৯' -> sb.append('0' + (ch - '০')) // Bengali digits
                ch.isLetterOrDigit() -> sb.append(bengaliFolds[ch] ?: ch)
                Character.getType(ch) == Character.NON_SPACING_MARK.toInt() ||
                    Character.getType(ch) == Character.COMBINING_SPACING_MARK.toInt() ->
                    if (ch in 'ঀ'..'৿') sb.append(bengaliFolds[ch] ?: ch) // keep Bengali vowel signs
                else -> sb.append(' ')
            }
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun tokens(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }

    /**
     * Scores how well [query] matches [haystack] (name, brand, category, aliases...).
     * Returns 0 for no match. Every query word must match some word.
     */
    fun score(query: String, haystack: List<String>): Int {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return 0
        val targetTokens = haystack.flatMap { tokens(it) }.distinct()
        if (targetTokens.isEmpty()) return 0
        var total = 0
        for (q in queryTokens) {
            val best = targetTokens.maxOf { tokenScore(q, it) }
            if (best == 0) return 0
            total += best
        }
        return total
    }

    private fun tokenScore(query: String, target: String): Int {
        if (target == query) return 100
        if (target.startsWith(query)) return 80
        if (query.length >= 3 && target.contains(query)) return 60
        val allowed = when {
            query.length <= 3 -> 0
            query.length <= 6 -> 1
            else -> 2
        }
        if (allowed == 0) return 0
        // Compare with the whole word, and with a word prefix of the same length (typing in progress).
        val distance = minOf(
            damerauLevenshtein(query, target, allowed),
            damerauLevenshtein(query, target.take(query.length), allowed),
        )
        return if (distance <= allowed) 40 - distance * 10 else 0
    }

    /** Optimal string alignment distance; returns [limit] + 1 early when clearly too far apart. */
    internal fun damerauLevenshtein(a: String, b: String, limit: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = minOf(v, d[i - 2][j - 2] + 1)
                }
                d[i][j] = v
                rowMin = minOf(rowMin, v)
            }
            if (rowMin > limit) return limit + 1
        }
        return d[a.length][b.length]
    }
}
