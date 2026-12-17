package com.satisebika.hardware.feature.admincash

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.ExpenseCategories
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ExpensesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeCashRepository()
    private val clock = FakeClock(Instant.parse("2026-12-17T20:00:00Z")) // 18 Dec in the shop

    @Test
    fun `asks for the last 30 shop days first`() {
        ExpensesViewModel(repository, clock)
        assertEquals(LocalDate.of(2026, 11, 19) to LocalDate.of(2026, 12, 18), repository.ranges.last())
    }

    @Test
    fun `a blank amount is refused`() {
        val vm = ExpensesViewModel(repository, clock)
        vm.openForm()
        vm.saveForm()
        assertTrue(vm.state.value.form!!.amountError)
        assertTrue(repository.drafts.isEmpty())
    }

    @Test
    fun `saving adds the expense and totals follow`() {
        val vm = ExpensesViewModel(repository, clock)
        vm.openForm()
        vm.onFormCategory(ExpenseCategories.RENT)
        vm.onFormAmount("5000")
        vm.onFormPaidFrom(PaidFrom.OTHER)
        vm.saveForm()
        assertNull(vm.state.value.form)
        assertEquals(ExpenseCategories.RENT, repository.drafts.single().category)
        vm.openForm()
        vm.onFormAmount("40")
        vm.saveForm()
        val state = vm.state.value
        assertEquals(5040.0, state.total, 0.0)
        assertEquals(40.0, state.fromCash, 0.0)
        assertEquals(ExpenseCategories.RENT, state.byCategory.first().first)
    }

    @Test
    fun `a retry keeps the same id`() {
        val vm = ExpensesViewModel(repository, clock)
        vm.openForm()
        vm.onFormAmount("100")
        repository.failNext = AdminError.OFFLINE
        vm.saveForm()
        assertNotNull(vm.state.value.form!!.error)
        vm.saveForm()
        assertEquals(1, repository.attempts.toSet().size)
        assertEquals(2, repository.attempts.size)
    }

    @Test
    fun `deleting removes the row`() {
        val vm = ExpensesViewModel(repository, clock)
        vm.openForm()
        vm.onFormAmount("100")
        vm.saveForm()
        vm.delete(1)
        assertTrue(vm.state.value.expenses.isEmpty())
    }
}
