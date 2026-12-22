package com.satisebika.hardware.core.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchMatcherTest {
    private val cement = listOf("আলট্রাটেক সিমেন্ট", "UltraTech Cement", "UltraTech")
    private val rod = listOf("শ্যাম স্টিল রড", "Shyam Steel Rod", "Shyam Steel")
    private val tank = listOf("জলের ট্যাঙ্ক", "Water Tank")

    @Test fun exactEnglish() = assertTrue(SearchMatcher.score("cement", cement) > 0)

    @Test fun englishTypo() {
        assertTrue(SearchMatcher.score("cemnet", cement) > 0)
        assertTrue(SearchMatcher.score("ultratek", cement) > 0)
    }

    @Test fun prefixWhileTyping() = assertTrue(SearchMatcher.score("ult", cement) > 0)

    @Test fun bengaliExact() = assertTrue(SearchMatcher.score("সিমেন্ট", cement) > 0)

    @Test fun bengaliSpellingVariants() {
        // সিমেণ্ট / ষিমেন্ট are common alternative spellings
        assertTrue(SearchMatcher.score("সিমেণ্ট", cement) > 0)
        assertTrue(SearchMatcher.score("ষ্টিল", rod) > 0)
        assertTrue(SearchMatcher.score("ট্যাংক", tank) > 0 || SearchMatcher.score("ট্যাঙ্ক", tank) > 0)
    }

    @Test fun allWordsMustMatch() {
        assertTrue(SearchMatcher.score("steel rod", rod) > 0)
        assertEquals(0, SearchMatcher.score("steel cement", rod))
    }

    @Test fun shortWordsNeedExactOrPrefix() = assertEquals(0, SearchMatcher.score("rid", rod))

    @Test fun unrelatedScoresZero() = assertEquals(0, SearchMatcher.score("paint", cement))

    @Test fun exactBeatsTypo() =
        assertTrue(SearchMatcher.score("cement", cement) > SearchMatcher.score("cemnet", cement))

    @Test fun bengaliDigitsBecomeAscii() = assertEquals("12 mm", SearchMatcher.normalize("১২ mm"))

    @Test fun correctionFixesTypo() =
        assertEquals("cement", SearchMatcher.correction("seement", listOf("Ultratech Cement", "TMT Rod")))

    @Test fun correctionKeepsGoodWords() =
        assertEquals("ultratech cement", SearchMatcher.correction("ultratech seement", listOf("Ultratech Cement")))

    @Test fun noCorrectionWhenSpelledRight() =
        assertEquals(null, SearchMatcher.correction("cem", listOf("Ultratech Cement")))

    @Test fun noCorrectionWhenNothingClose() =
        assertEquals(null, SearchMatcher.correction("paint", listOf("Ultratech Cement")))
}
