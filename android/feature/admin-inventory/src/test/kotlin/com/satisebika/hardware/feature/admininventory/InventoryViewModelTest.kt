package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InventoryViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeInventoryRepository(
        listOf(
            TestData.item("cement", qty = 20.0, cost = 350.0),
            TestData.item("wire", qty = 2.0, reorder = 5.0, cost = 60.0),
            TestData.item("tap", qty = 0.0),
            TestData.item("putty", tracked = false, qty = 0.0, stock = StockStatus.LOW),
        ),
    )

    @Test
    fun `counts low, out and not counted products`() {
        val vm = InventoryViewModel(repository, TestData.auth(Permissions.STOCK_EDIT, Permissions.PURCHASES_CREATE))
        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(3, state.countedCount)
        assertEquals(2, state.lowCount) // wire by its count, putty by its label
        assertEquals(1, state.outCount)
        assertEquals(1, state.notCountedCount)
        assertEquals(20 * 350.0 + 2 * 60.0, state.stockValue!!, 0.001)
        assertTrue(state.canStockIn)
    }

    @Test
    fun `filters and search narrow the list`() {
        val vm = InventoryViewModel(repository, TestData.auth(Permissions.STOCK_EDIT))
        vm.onFilter(InventoryFilter.OUT)
        assertEquals(listOf("tap"), vm.state.value.shown.map { it.id })
        vm.onFilter(InventoryFilter.ALL)
        vm.onQuery("WIR")
        assertEquals(listOf("wire"), vm.state.value.shown.map { it.id })
        assertFalse(vm.state.value.canStockIn)
    }

    @Test
    fun `stock value is hidden when costs are hidden`() {
        repository.items = repository.items.map { it.copy(avgCost = null) }
        val vm = InventoryViewModel(repository, TestData.auth(Permissions.STOCK_EDIT))
        assertNull(vm.state.value.stockValue)
    }

    @Test
    fun `giving barcodes reloads the list`() {
        val vm = InventoryViewModel(repository, TestData.auth(Permissions.STOCK_EDIT))
        assertEquals(4, vm.state.value.missingBarcodes)
        vm.assignBarcodes()
        assertEquals(4, vm.state.value.barcodesGiven)
        assertEquals(0, vm.state.value.missingBarcodes)
    }

    @Test
    fun `a failed load says why`() {
        repository.failNext = AdminError.OFFLINE
        val vm = InventoryViewModel(repository, TestData.auth(Permissions.STOCK_EDIT))
        assertEquals(AdminError.OFFLINE, vm.state.value.error)
        vm.refresh()
        assertNull(vm.state.value.error)
        assertEquals(4, vm.state.value.items.size)
    }
}
