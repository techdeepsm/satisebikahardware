package com.satisebika.hardware.feature.admincash

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CashViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeCashRepository()
    private val clock = FakeClock(Instant.parse("2026-12-17T20:00:00Z")) // 18 Dec in the shop
    private val today = LocalDate.of(2026, 12, 18)

    @Test
    fun `opens on the shop day with the opening filled in`() {
        val state = CashViewModel(repository, clock).state.value
        assertEquals(today, repository.days.last())
        assertEquals("1000", state.opening)
        assertEquals(1500.0, state.expected!!, 0.0)
        assertNull(state.difference)
        assertFalse(state.canGoForward)
    }

    @Test
    fun `typing a count shows short or extra`() {
        val vm = CashViewModel(repository, clock)
        vm.onCounted("1450")
        assertEquals(-50.0, vm.state.value.difference!!, 0.0)
        vm.onOpening("1100")
        assertEquals(1600.0, vm.state.value.expected!!, 0.0)
        assertEquals(-150.0, vm.state.value.difference!!, 0.0)
    }

    @Test
    fun `closing needs a count and then saves`() {
        val vm = CashViewModel(repository, clock)
        vm.close()
        assertEquals(CloseProblem.BAD_COUNTED, vm.state.value.problem)
        assertTrue(repository.closed.isEmpty())
        vm.onCounted("1500")
        vm.close()
        assertEquals(Triple(today, 1000.0, 1500.0), repository.closed.single())
        assertEquals(1, vm.state.value.savedCount)
        assertEquals(0.0, vm.state.value.day!!.close!!.difference, 0.0)
    }

    @Test
    fun `a refused close keeps what was typed`() {
        val vm = CashViewModel(repository, clock)
        vm.onCounted("1400")
        repository.failNext = AdminError.NOT_ALLOWED
        vm.close()
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.saveError)
        assertEquals("1400", vm.state.value.counted)
    }

    @Test
    fun `days move back but never past today`() {
        val vm = CashViewModel(repository, clock)
        vm.previousDay()
        assertEquals(today.minusDays(1), repository.days.last())
        assertTrue(vm.state.value.canGoForward)
        vm.nextDay()
        vm.nextDay()
        assertEquals(today, vm.state.value.date)
        vm.onDate(today.plusDays(5))
        assertEquals(today, vm.state.value.date)
    }
}
