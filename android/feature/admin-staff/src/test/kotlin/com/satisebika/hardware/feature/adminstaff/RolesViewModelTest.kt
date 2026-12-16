package com.satisebika.hardware.feature.adminstaff

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.RoleProblem
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffRole
import com.satisebika.hardware.core.testing.FakeAdminStaffRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RolesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val owner = StaffRole("owner", LocalizedText("মালিক", "Owner"), Permissions.ALL, isSystem = true)
    private val staff = StaffRole("staff", LocalizedText("কর্মী", "Staff"), Permissions.STAFF_DEFAULT, isSystem = true)
    private val cashier = StaffRole("cashier", LocalizedText("ক্যাশিয়ার", "Cashier"), setOf(Permissions.STOCK_EDIT), isSystem = false)
    private val helper = StaffRole("helper", LocalizedText("সহকারী", "Helper"), setOf(Permissions.DASHBOARD_VIEW), isSystem = false)

    private val repository = FakeAdminStaffRepository(
        members = listOf(
            StaffMember("u1", "owner@shop.in", "", "owner", true),
            StaffMember("u2", "rahim@shop.in", "", "cashier", true),
        ),
        roles = listOf(owner, staff, cashier, helper),
    )

    private fun viewModel() = RolesViewModel(repository)

    @Test
    fun `loads roles and counts people in each`() {
        val state = viewModel().state.value
        assertEquals(listOf("owner", "staff", "cashier", "helper"), state.roles.map { it.id })
        assertEquals(1, state.peopleIn("cashier"))
        assertEquals(0, state.peopleIn("helper"))
    }

    @Test
    fun `without staff access the counts are left out`() {
        repository.failures["directory"] = AdminError.NOT_ALLOWED
        val state = viewModel().state.value
        assertNull(state.error)
        assertNull(state.peopleIn("cashier"))
    }

    @Test
    fun `a new role needs a name and a permission`() {
        val vm = viewModel()
        vm.openNew()
        vm.save()
        assertEquals(setOf(RoleProblem.NAME_MISSING, RoleProblem.NO_PERMISSIONS), vm.state.value.problems)
        assertTrue(vm.state.value.showProblems)

        vm.editName(en = "Delivery")
        vm.togglePermission(Permissions.ENQUIRIES_VIEW)
        vm.save()
        assertNull(vm.state.value.draft)
        assertEquals(RolesMessage.SAVED, vm.state.value.message)
        assertTrue(vm.state.value.roles.any { it.name.en == "Delivery" && Permissions.ENQUIRIES_VIEW in it.permissions })
    }

    @Test
    fun `editing a role keeps permissions the screen doesn't show`() {
        val vm = viewModel()
        vm.openEdit("owner")
        vm.editName(en = "Shop owner")
        vm.save()
        val saved = vm.state.value.roles.first { it.id == "owner" }
        assertEquals("Shop owner", saved.name.en)
        assertTrue(Permissions.PUSH_SEND in saved.permissions)
    }

    @Test
    fun `built-in roles and roles in use can't be deleted`() {
        val state = viewModel().state.value
        assertFalse(state.canDelete(owner))
        assertFalse(state.canDelete(cashier))
        assertTrue(state.canDelete(helper))
    }

    @Test
    fun `deleting an empty role waits for the confirm`() {
        val vm = viewModel()
        vm.askDelete("cashier")
        assertNull(vm.state.value.confirmDelete)
        vm.askDelete("helper")
        vm.cancelDelete()
        assertEquals(4, vm.state.value.roles.size)
        vm.askDelete("helper")
        vm.confirmDelete()
        assertFalse(vm.state.value.roles.any { it.id == "helper" })
        assertEquals(RolesMessage.DELETED, vm.state.value.message)
    }
}
