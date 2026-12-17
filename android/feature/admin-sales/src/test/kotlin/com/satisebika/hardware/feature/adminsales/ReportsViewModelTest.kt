package com.satisebika.hardware.feature.adminsales

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ReportsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeSalesRepository()
    private val clock = FakeClock(Instant.parse("2026-12-17T06:00:00Z")) // Thursday 17 Dec

    @Test
    fun `ranges cover the right days`() {
        val today = LocalDate.of(2026, 12, 17)
        assertEquals(today to today, ReportsViewModel.bounds(ReportRange.TODAY, today))
        assertEquals(LocalDate.of(2026, 12, 14) to today, ReportsViewModel.bounds(ReportRange.WEEK, today))
        assertEquals(LocalDate.of(2026, 12, 1) to today, ReportsViewModel.bounds(ReportRange.MONTH, today))
        assertEquals(LocalDate.of(2026, 11, 1) to LocalDate.of(2026, 11, 30), ReportsViewModel.bounds(ReportRange.LAST_MONTH, today))
        assertEquals(
            LocalDate.of(2026, 12, 1) to LocalDate.of(2026, 12, 31),
            ReportsViewModel.bounds(ReportRange.LAST_MONTH, LocalDate.of(2027, 1, 5)),
        )
    }

    @Test
    fun `changing the range loads it`() {
        val vm = ReportsViewModel(repository, clock)
        assertEquals(250.0, vm.state.value.report!!.netProfit, 0.0)
        vm.onRange(ReportRange.MONTH)
        assertEquals(LocalDate.of(2026, 12, 1) to LocalDate.of(2026, 12, 17), repository.ranges.last())
        assertEquals("sales-2026-12-01-to-2026-12-17.csv", vm.exportName())
    }

    @Test
    fun `a failed download says so`() = runTest {
        val vm = ReportsViewModel(repository, clock)
        repository.failNext = AdminError.OFFLINE
        assertNull(vm.buildCsv())
        assertEquals(AdminError.OFFLINE, vm.state.value.exportError)
        assertTrue(vm.buildCsv()!!.startsWith("\uFEFF"))
    }
}
