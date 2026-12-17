package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class StockInViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeInventoryRepository(
        listOf(TestData.item("cement", cost = 350.0), TestData.item("wire"), TestData.item("tap")),
    )
    private val clock = FakeClock(Instant.parse("2026-12-17T20:00:00Z")) // 18 Dec, 01:30 in the shop

    private fun viewModel() = StockInViewModel(repository, clock)

    @Test
    fun `the date is the shop's day`() {
        assertEquals(LocalDate.of(2026, 12, 18), viewModel().state.value.date)
    }

    @Test
    fun `a bill needs at least one item`() {
        val vm = viewModel()
        vm.save()
        assertEquals(StockInProblem.NO_ITEMS, vm.state.value.problem)
        assertTrue(repository.purchases.isEmpty())
    }

    @Test
    fun `lines start from the average cost and add up to the total`() {
        val vm = viewModel()
        vm.addItem(vm.state.value.products.first { it.id == "cement" })
        vm.addItem(vm.state.value.products.first { it.id == "wire" })
        assertEquals("350", vm.state.value.lines[0].cost)
        assertEquals("", vm.state.value.lines[1].cost)
        assertTrue(vm.state.value.pickList.none { it.id == "cement" })

        vm.onLineQty("cement", "10")
        vm.onLineQty("wire", "2.5")
        vm.onLineCost("wire", "60.10")
        assertEquals(3500.0 + 150.25, vm.state.value.total, 0.001)
        assertEquals(vm.state.value.total, vm.state.value.paidValue!!, 0.0)
    }

    @Test
    fun `bad lines are marked and nothing is saved`() {
        val vm = viewModel()
        vm.addItem(vm.state.value.products.first { it.id == "wire" })
        vm.onLineQty("wire", "0")
        vm.save()
        assertEquals(StockInProblem.BAD_LINES, vm.state.value.problem)
        assertTrue(vm.state.value.lines.single().qtyError)
        assertTrue(vm.state.value.lines.single().costError)
        assertTrue(repository.purchases.isEmpty())
    }

    @Test
    fun `paying more than the total is refused`() {
        val vm = viewModel()
        vm.addItem(vm.state.value.products.first { it.id == "cement" })
        vm.onLineQty("cement", "1")
        vm.onPaid("400")
        vm.save()
        assertEquals(StockInProblem.PAID_TOO_MUCH, vm.state.value.problem)
    }

    @Test
    fun `a saved bill carries every detail, and a retry reuses its id`() {
        val vm = viewModel()
        vm.pickSupplier(vm.state.value.suppliers.first())
        vm.onInvoice("INV-7")
        vm.addItem(vm.state.value.products.first { it.id == "cement" })
        vm.onLineQty("cement", "10")
        vm.onPaid("1000")
        vm.onPaidFrom(PaidFrom.OTHER)

        repository.failNext = AdminError.OFFLINE
        vm.save()
        assertEquals(AdminError.OFFLINE, vm.state.value.error)
        assertNull(vm.state.value.savedTotal)
        vm.save()

        assertEquals(2, repository.purchaseAttempts.size)
        assertEquals(repository.purchaseAttempts[0], repository.purchaseAttempts[1])
        val draft = repository.purchases.single()
        assertEquals("Das Traders", draft.supplierName)
        assertEquals("9000000000", draft.supplierPhone)
        assertEquals("INV-7", draft.invoiceNo)
        assertEquals(1000.0, draft.paid, 0.0)
        assertEquals(PaidFrom.OTHER, draft.paidFrom)
        assertEquals(10.0, draft.lines.single().qty, 0.0)
        assertEquals(3500.0, vm.state.value.savedTotal!!, 0.0)
    }

    @Test
    fun `a future date is pulled back to today`() {
        val vm = viewModel()
        vm.onDate(LocalDate.of(2027, 1, 1))
        assertEquals(LocalDate.of(2026, 12, 18), vm.state.value.date)
    }
}
