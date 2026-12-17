package com.satisebika.hardware.feature.adminsales

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NewSaleViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val sales = FakeSalesRepository()
    private val items = FakeItems(
        listOf(TestData.item("cement", qty = 3.0), TestData.item("wire", tracked = false, price = null), TestData.item("tap", qty = 0.0)),
    )

    private fun viewModel(permissions: Set<String> = setOf(Permissions.SALES_CREATE)) =
        NewSaleViewModel(sales, items, TestData.auth(permissions))

    private fun NewSaleViewModel.add(id: String) = addItem(state.value.products.first { it.id == id })

    @Test
    fun `a bill needs an item`() {
        val vm = viewModel()
        vm.save()
        assertEquals(BillProblem.NO_ITEMS, vm.state.value.problem)
        assertTrue(sales.drafts.isEmpty())
    }

    @Test
    fun `a new line starts at one with the shop price`() {
        val vm = viewModel()
        vm.add("cement")
        val line = vm.state.value.lines.single()
        assertEquals("1", line.qty)
        assertEquals("420", line.price)
        assertEquals(420.0, vm.state.value.total, 0.0)
        assertFalse(vm.state.value.pickList.any { it.id == "cement" })
    }

    @Test
    fun `a counted product can't be sold beyond the shelf`() {
        val vm = viewModel()
        vm.add("cement")
        vm.onLineQty("cement", "4")
        assertTrue(vm.state.value.lines.single().tooMany)
        vm.save()
        assertEquals(BillProblem.BAD_LINES, vm.state.value.problem)
        assertTrue(vm.state.value.lines.single().qtyError)
        assertTrue(sales.drafts.isEmpty())
    }

    @Test
    fun `a product with no price needs one typed`() {
        val vm = viewModel()
        vm.add("wire")
        vm.save()
        assertTrue(vm.state.value.lines.single().priceError)
        vm.onLinePrice("wire", "30")
        vm.onLineQty("wire", "2.5")
        vm.save()
        assertEquals(75.0, sales.drafts.single().cash, 0.0)
    }

    @Test
    fun `discount comes off and the rest goes to the first blank box`() {
        val vm = viewModel()
        vm.add("cement")
        vm.onLineQty("cement", "2")
        vm.onDiscount("40")
        vm.onCash("300")
        vm.save()
        val draft = sales.drafts.single()
        assertEquals(40.0, draft.discount, 0.0)
        assertEquals(300.0, draft.cash, 0.0)
        assertEquals(500.0, draft.upi, 0.0)
        assertEquals(0.0, draft.due, 0.0)
        assertNotNull(vm.state.value.saved)
    }

    @Test
    fun `a discount above the bill is refused`() {
        val vm = viewModel()
        vm.add("cement")
        vm.onDiscount("500")
        vm.save()
        assertEquals(BillProblem.BAD_DISCOUNT, vm.state.value.problem)
    }

    @Test
    fun `amounts that don't add up are refused`() {
        val vm = viewModel()
        vm.add("cement")
        vm.onCash("100")
        vm.onUpi("100")
        vm.onDue("100")
        vm.save()
        assertEquals(BillProblem.BAD_SPLIT, vm.state.value.problem)
    }

    @Test
    fun `money due needs a customer`() {
        val vm = viewModel()
        vm.add("cement")
        vm.onCash("20")
        vm.onUpi("0")
        vm.save()
        assertEquals(BillProblem.NEED_CUSTOMER, vm.state.value.problem)
        vm.onCustomer("Ramesh")
        vm.save()
        assertEquals(400.0, sales.drafts.single().due, 0.0)
        assertEquals("Ramesh", sales.drafts.single().customerName)
    }

    @Test
    fun `a failed save keeps the same id for the retry`() {
        val vm = viewModel()
        vm.add("cement")
        sales.failNext = AdminError.OFFLINE
        vm.save()
        assertEquals(AdminError.OFFLINE, vm.state.value.error)
        assertNull(vm.state.value.saved)
        vm.save()
        assertEquals(2, sales.attempts.size)
        assertEquals(sales.attempts[0], sales.attempts[1])
        assertNotNull(vm.state.value.saved)
    }

    @Test
    fun `profit is shown only to roles that see reports`() {
        assertFalse(viewModel().canSeeProfit)
        assertTrue(viewModel(setOf(Permissions.SALES_CREATE, Permissions.REPORTS_VIEW)).canSeeProfit)
    }
}
