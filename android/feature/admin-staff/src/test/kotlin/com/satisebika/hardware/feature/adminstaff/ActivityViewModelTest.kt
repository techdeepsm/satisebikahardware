package com.satisebika.hardware.feature.adminstaff

import com.satisebika.hardware.core.domain.StaffRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AuditAction
import com.satisebika.hardware.core.model.AuditChange
import com.satisebika.hardware.core.model.AuditEntry
import com.satisebika.hardware.core.testing.FakeAdminActivityRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class ActivityViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private fun entries(count: Int) = (count downTo 1).map { id ->
        AuditEntry(
            id = id.toLong(),
            at = Instant.EPOCH.plusSeconds(id * 60L),
            actorEmail = "owner@shop.in",
            table = "products",
            label = "Pipe $id",
            action = AuditAction.UPDATE,
            changes = listOf(AuditChange("price", "100", "120")),
        )
    }

    @Test
    fun `a short log loads in one go`() {
        val vm = ActivityViewModel(FakeAdminActivityRepository(entries(3)))
        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(listOf(3L, 2L, 1L), state.entries.map { it.id })
        assertTrue(state.endReached)
    }

    @Test
    fun `older entries load after the oldest one shown`() {
        val total = StaffRules.ACTIVITY_PAGE + 5
        val repository = FakeAdminActivityRepository(entries(total))
        val vm = ActivityViewModel(repository)
        assertEquals(StaffRules.ACTIVITY_PAGE, vm.state.value.entries.size)
        assertFalse(vm.state.value.endReached)

        vm.loadMore()

        assertEquals(total, vm.state.value.entries.size)
        assertTrue(vm.state.value.endReached)
        assertEquals(listOf(null, 6L), repository.requests)
        vm.loadMore()
        assertEquals(2, repository.requests.size)
    }

    @Test
    fun `a failed load shows the error`() {
        val repository = FakeAdminActivityRepository(entries(2))
        repository.failure = AdminError.NOT_ALLOWED
        assertEquals(AdminError.NOT_ALLOWED, ActivityViewModel(repository).state.value.error)
    }

    @Test
    fun `tapping an entry opens and closes its changes`() {
        val vm = ActivityViewModel(FakeAdminActivityRepository(entries(2)))
        vm.toggle(2L)
        assertTrue(2L in vm.state.value.expanded)
        vm.toggle(2L)
        assertTrue(vm.state.value.expanded.isEmpty())
        assertNull(vm.state.value.moreError)
    }
}
