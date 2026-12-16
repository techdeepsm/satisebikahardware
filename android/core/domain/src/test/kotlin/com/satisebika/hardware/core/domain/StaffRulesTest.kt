package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.RoleDraft
import com.satisebika.hardware.core.model.RoleProblem
import com.satisebika.hardware.core.model.StaffDraft
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffProblem
import com.satisebika.hardware.core.model.StaffRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffRulesTest {
    private val owner = StaffRole("owner", LocalizedText("মালিক", "Owner"), Permissions.ALL, isSystem = true)
    private val staff = StaffRole("staff", LocalizedText("কর্মী", "Staff"), Permissions.STAFF_DEFAULT, isSystem = true)
    private val roles = listOf(owner, staff)

    private val deepu = StaffMember("u1", "owner@shop.in", "Deepu", "owner", active = true)
    private val rahim = StaffMember("u2", "rahim@shop.in", "", "staff", active = true)

    @Test
    fun `adding staff needs a valid email and a role`() {
        assertEquals(setOf(StaffProblem.EMAIL_INVALID, StaffProblem.ROLE_MISSING), StaffRules.staffProblems(StaffDraft("nope")))
        assertTrue(StaffRules.staffProblems(StaffDraft(" Rahim@Shop.in ", roleId = "staff")).isEmpty())
    }

    @Test
    fun `a role needs a name in either language and one permission`() {
        assertEquals(setOf(RoleProblem.NAME_MISSING, RoleProblem.NO_PERMISSIONS), StaffRules.roleProblems(RoleDraft()))
        assertTrue(StaffRules.roleProblems(RoleDraft(nameEn = "Cashier", permissions = setOf(Permissions.STOCK_EDIT))).isEmpty())
    }

    @Test
    fun `the last manager can't be demoted, switched off or removed`() {
        val members = listOf(deepu, rahim)
        assertTrue(StaffRules.leavesNoManager(members, roles, "u1", "staff", newActive = true))
        assertTrue(StaffRules.leavesNoManager(members, roles, "u1", "owner", newActive = false))
        assertTrue(StaffRules.leavesNoManager(members, roles, "u1", null, newActive = false))
        assertFalse(StaffRules.leavesNoManager(members, roles, "u2", null, newActive = false))
    }

    @Test
    fun `a second manager makes the change safe`() {
        val members = listOf(deepu, rahim.copy(roleId = "owner"))
        assertFalse(StaffRules.leavesNoManager(members, roles, "u1", "staff", newActive = true))
    }

    @Test
    fun `people are counted only while active`() {
        val members = listOf(deepu, rahim, rahim.copy(userId = "u3", active = false))
        assertEquals(1, StaffRules.peopleIn("staff", members))
    }

    @Test
    fun `editing keeps permissions the screen doesn't list`() {
        val draft = StaffRules.draftOf(owner)
        assertTrue(Permissions.PUSH_SEND in draft.permissions)
        val listed = StaffRules.GROUPS.flatMap { group -> group.permissions.map { it.key } }
        assertFalse(Permissions.PUSH_SEND in listed)
        assertTrue(Permissions.STAFF_MANAGE in listed)
    }
}
