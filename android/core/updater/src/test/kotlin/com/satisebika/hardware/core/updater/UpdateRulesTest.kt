package com.satisebika.hardware.core.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    @Test
    fun `versions read with or without a v`() {
        assertEquals(listOf(1, 2, 6), UpdateRules.parse("v1.2.6"))
        assertEquals(listOf(1, 2, 6), UpdateRules.parse("1.2.6"))
        assertNull(UpdateRules.parse("0.1.0-dev"))
        assertNull(UpdateRules.parse("1.2.6-debug"))
        assertNull(UpdateRules.parse(""))
    }

    @Test
    fun `newer compares each number in turn`() {
        assertTrue(UpdateRules.isNewer("1.2.10", "1.2.9"))
        assertTrue(UpdateRules.isNewer("v1.3.0", "1.2.9"))
        assertTrue(UpdateRules.isNewer("1.2.1", "1.2"))
        assertFalse(UpdateRules.isNewer("1.2.5", "1.2.5"))
        assertFalse(UpdateRules.isNewer("1.2.4", "1.2.5"))
        assertFalse(UpdateRules.isNewer("1.2.6", "0.1.0-dev"))
    }

    @Test
    fun `only release builds with a plain version update themselves`() {
        assertTrue(UpdateRules.canSelfUpdate("1.2.6", debug = false))
        assertFalse(UpdateRules.canSelfUpdate("1.2.6", debug = true))
        assertFalse(UpdateRules.canSelfUpdate("0.1.0-dev", debug = false))
    }

    @Test
    fun `downloads come only from this project's releases`() {
        assertTrue(UpdateRules.isTrustedDownload("https://github.com/techdeepsm/satisebikahardware/releases/download/v1.2.6/app-release.apk"))
        assertFalse(UpdateRules.isTrustedDownload("https://github.com/someone/else/releases/download/v1/app-release.apk"))
        assertFalse(UpdateRules.isTrustedDownload("http://github.com/techdeepsm/satisebikahardware/releases/download/v1/app-release.apk"))
        assertFalse(UpdateRules.isTrustedDownload("https://github.com/techdeepsm/satisebikahardware/releases/download/../x.apk"))
    }
}
