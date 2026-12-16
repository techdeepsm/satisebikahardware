package com.satisebika.hardware.core.domain

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class AdminSignInRulesTest {
    @Test
    fun `email is trimmed and lower-cased`() {
        assertEquals("owner@shop.in", AdminSignInRules.cleanEmail("  Owner@Shop.IN "))
    }

    @Test
    fun `a form needs a real-looking email and a password`() {
        assertTrue(AdminSignInRules.canSubmit("owner@shop.in", "secret"))
        assertFalse(AdminSignInRules.canSubmit("owner@shop.in", ""))
        assertFalse(AdminSignInRules.canSubmit("owner", "secret"))
        assertFalse(AdminSignInRules.canSubmit("owner@shop", "secret"))
    }
}
