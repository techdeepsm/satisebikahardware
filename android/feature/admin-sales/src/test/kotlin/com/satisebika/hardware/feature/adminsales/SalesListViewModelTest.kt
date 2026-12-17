package com.satisebika.hardware.feature.adminsales

import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SalesListViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeSalesRepository().apply {
        sales = listOf(TestData.sale(1, 500.0, due = 100.0), TestData.sale(2, 300.0), TestData.sale(3, 900.0, void = true))
    }
    private val clock = FakeClock(Instant.parse("2026-12-17T20:00:00Z")) // 18 Dec in the shop

    private fun viewModel(permissions: Set<String>) = SalesListViewModel(repository, clock, TestData.auth(permissions))

    @Test
    fun `totals leave out cancelled bills`() {
        val state = viewModel(setOf(Permissions.SALES_CREATE, Permissions.REPORTS_VIEW)).state.value
        assertEquals(800.0, state.total, 0.0)
        assertEquals(2, state.bills)
        assertEquals(100.0, state.due, 0.0)
        assertEquals(80.0, state.profit!!, 0.0)
    }

    @Test
    fun `profit is hidden from staff`() {
        assertNull(viewModel(setOf(Permissions.SALES_CREATE)).state.value.profit)
    }

    @Test
    fun `periods ask for the right shop days`() {
        val vm = viewModel(setOf(Permissions.SALES_CREATE))
        assertEquals(LocalDate.of(2026, 12, 18) to LocalDate.of(2026, 12, 18), repository.ranges.last())
        vm.onPeriod(SalesPeriod.WEEK)
        assertEquals(LocalDate.of(2026, 12, 12) to LocalDate.of(2026, 12, 18), repository.ranges.last())
    }
}
