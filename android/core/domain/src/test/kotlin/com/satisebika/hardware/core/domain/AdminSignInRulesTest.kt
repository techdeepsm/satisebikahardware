package com.satisebika.hardware.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminSignInRulesTest {
    @Test
    fun `email is trimmed and lower-cased`() {
        assertEquals("owner@shop.in", AdminSignInRules.cleanEmail("  Owner@Shop.IN "))
    }

    @Test
    fun `a mobile number maps to its login whatever the spacing or country code`() {
        val login = "m9876543210@login.satisebika.invalid"
        assertEquals(login, AdminSignInRules.loginEmail("98765 43210"))
        assertEquals(login, AdminSignInRules.loginEmail("+91 98765-43210"))
        assertEquals(login, AdminSignInRules.loginEmail("09876543210"))
        assertNull(AdminSignInRules.loginEmail("12345"))
        assertNull(AdminSignInRules.loginEmail("5876543210"))
    }

    @Test
    fun `a username maps to its login in small letters`() {
        assertEquals("u.ramesh.k@login.satisebika.invalid", AdminSignInRules.loginEmail("Ramesh.K"))
        assertNull(AdminSignInRules.loginEmail("ab"))
        assertNull(AdminSignInRules.loginEmail("9lives"))
    }

    @Test
    fun `stored logins read back as the mobile number or username`() {
        assertEquals("9876543210", AdminSignInRules.display("m9876543210@login.satisebika.invalid"))
        assertEquals("ramesh.k", AdminSignInRules.display("u.ramesh.k@login.satisebika.invalid"))
        assertEquals("owner@shop.in", AdminSignInRules.display("owner@shop.in"))
    }

    @Test
    fun `sign-in takes a mobile number, username or email with a password`() {
        assertTrue(AdminSignInRules.canSubmit("owner@shop.in", "secret"))
        assertTrue(AdminSignInRules.canSubmit("9876543210", "secret"))
        assertTrue(AdminSignInRules.canSubmit("owner", "secret"))
        assertFalse(AdminSignInRules.canSubmit("owner@shop.in", ""))
        assertFalse(AdminSignInRules.canSubmit("owner@shop", "secret"))
        assertFalse(AdminSignInRules.canSubmit("12", "secret"))
    }

    @Test
    fun `making a login needs a mobile or username, a 6-digit code and a matching password`() {
        assertTrue(AdminSignInRules.canCreate("9876543210", "123456", "longpass", "longpass"))
        assertFalse(AdminSignInRules.canCreate("owner@shop.in", "123456", "longpass", "longpass"))
        assertFalse(AdminSignInRules.canCreate("9876543210", "12345", "longpass", "longpass"))
        assertFalse(AdminSignInRules.canCreate("9876543210", "123456", "short", "short"))
        assertFalse(AdminSignInRules.canCreate("9876543210", "123456", "longpass", "longpas"))
    }
}
