package com.satisebika.hardware.feature.adminstaff

import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.StaffInvite
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffProblem
import com.satisebika.hardware.core.model.StaffRole
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import com.satisebika.hardware.core.testing.FakeAdminStaffRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class StaffViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val owner = StaffRole("owner", LocalizedText("মালিক", "Owner"), Permissions.ALL, isSystem = true)
    private val staff = StaffRole("staff", LocalizedText("কর্মী", "Staff"), Permissions.STAFF_DEFAULT, isSystem = true)
    private val cashier = StaffRole("cashier", LocalizedText("ক্যাশিয়ার", "Cashier"), setOf(Permissions.STOCK_EDIT), isSystem = false)

    private val me = StaffMember("u1", "owner@shop.in", "Deepu", "owner", active = true)
    private val rahim = StaffMember("u2", "rahim@shop.in", "Rahim", "staff", active = true)

    private val repository = FakeAdminStaffRepository(
        members = listOf(me, rahim),
        roles = listOf(owner, staff, cashier),
        invites = listOf(StaffInvite("new@shop.in", "", "staff", Instant.EPOCH)),
    )
    private val auth = FakeAdminAuthRepository(
        initial = AdminSession.SignedIn(AdminAccount("u1", "owner@shop.in", "Deepu", owner.name, Permissions.ALL)),
    )

    private fun viewModel() = StaffViewModel(repository, auth)

    @Test
    fun `loads people, invites and roles`() {
        val state = viewModel().state.value
        assertFalse(state.loading)
        assertEquals(listOf("u1", "u2"), state.members.map { it.userId })
        assertEquals(listOf("new@shop.in"), state.invites.map { it.email })
        assertTrue(state.isMe("u1"))
    }

    @Test
    fun `a failed load shows the error`() {
        repository.failures["directory"] = AdminError.OFFLINE
        assertEquals(AdminError.OFFLINE, viewModel().state.value.error)
    }

    @Test
    fun `adding starts on a role that isn't built in`() {
        val vm = viewModel()
        vm.openAdd()
        assertEquals("cashier", vm.state.value.adding?.roleId)
    }

    @Test
    fun `a bad email is pointed out and nothing is sent`() {
        val vm = viewModel()
        vm.openAdd()
        vm.editAdd { it.copy(email = "12345") }
        vm.submitAdd()
        assertTrue(vm.state.value.showProblems)
        assertEquals(setOf(StaffProblem.EMAIL_INVALID), vm.state.value.problems)
        assertEquals(1, repository.invites.size)
    }

    @Test
    fun `an email with no login yet becomes a waiting invite`() {
        val vm = viewModel()
        vm.openAdd()
        vm.editAdd { it.copy(email = "salma@shop.in", displayName = "Salma") }
        vm.submitAdd()
        val state = vm.state.value
        assertNull(state.adding)
        assertEquals(StaffMessage.INVITED, state.message)
        assertTrue(state.invites.any { it.email == "salma@shop.in" })
    }

    @Test
    fun `a mobile number becomes a waiting invite with a join code`() {
        val vm = viewModel()
        vm.openAdd()
        vm.editAdd { it.copy(email = "98765 43210", displayName = "Nilu") }
        vm.submitAdd()
        val invite = vm.state.value.invites.single { it.displayName == "Nilu" }
        assertEquals("9876543210", invite.login)
        assertEquals("123456", invite.joinCode)
    }

    @Test
    fun `an email with a confirmed login is added at once`() {
        repository.confirmedLogins += "salma@shop.in"
        val vm = viewModel()
        vm.openAdd()
        vm.editAdd { it.copy(email = "salma@shop.in") }
        vm.submitAdd()
        assertEquals(StaffMessage.ADDED, vm.state.value.message)
        assertTrue(vm.state.value.members.any { it.email == "salma@shop.in" })
    }

    @Test
    fun `you can't change your own role or switch yourself off`() {
        val vm = viewModel()
        vm.openEdit("u1")
        vm.edit { it.copy(displayName = "Deepu S", roleId = "staff", active = false) }
        val edit = vm.state.value.editing!!
        assertEquals("Deepu S", edit.displayName)
        assertEquals("owner", edit.roleId)
        assertTrue(edit.active)
        vm.askRemove("u1")
        assertNull(vm.state.value.confirmRemove)
    }

    @Test
    fun `changing someone's role saves it`() {
        val vm = viewModel()
        vm.openEdit("u2")
        vm.edit { it.copy(roleId = "cashier") }
        vm.saveEdit()
        assertNull(vm.state.value.editing)
        assertEquals("cashier", vm.state.value.members.first { it.userId == "u2" }.roleId)
        assertEquals(StaffMessage.SAVED, vm.state.value.message)
    }

    @Test
    fun `the last manager can't be demoted`() {
        val vm = StaffViewModel(repository, FakeAdminAuthRepository())
        vm.openEdit("u1")
        vm.edit { it.copy(roleId = "staff") }
        assertTrue(vm.state.value.editLeavesNoManager)
        vm.saveEdit()
        assertEquals("owner", repository.members.first { it.userId == "u1" }.roleId)
    }

    @Test
    fun `removing waits for the confirm`() {
        val vm = viewModel()
        vm.askRemove("u2")
        assertEquals(2, vm.state.value.members.size)
        vm.cancelRemove()
        vm.askRemove("u2")
        vm.confirmRemove()
        assertEquals(listOf("u1"), vm.state.value.members.map { it.userId })
        assertEquals(StaffMessage.REMOVED, vm.state.value.message)
    }

    @Test
    fun `a refused remove keeps the person and shows why`() {
        repository.failures["remove"] = AdminError.NOT_ALLOWED
        val vm = viewModel()
        vm.askRemove("u2")
        vm.confirmRemove()
        assertEquals(2, vm.state.value.members.size)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
    }

    @Test
    fun `cancelling an invite removes it`() {
        val vm = viewModel()
        vm.askCancelInvite("new@shop.in")
        vm.keepInvite()
        assertEquals(1, vm.state.value.invites.size)
        vm.askCancelInvite("new@shop.in")
        vm.confirmCancelInvite()
        assertTrue(vm.state.value.invites.isEmpty())
        assertEquals(StaffMessage.INVITE_CANCELLED, vm.state.value.message)
    }
}
