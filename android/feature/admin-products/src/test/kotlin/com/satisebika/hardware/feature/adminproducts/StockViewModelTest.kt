package com.satisebika.hardware.feature.adminproducts

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.testing.FakeAdminCatalogueRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StockViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAdminCatalogueRepository(
        TestData.products + TestData.product("p4", "Wall Putty", stock = StockStatus.LOW),
        listOf(TestData.cement, TestData.paint),
    )

    @Test
    fun `only active products are listed`() {
        val vm = StockViewModel(repository)
        assertEquals(listOf("p1", "p2", "p4"), vm.state.value.shown.map { it.id })
        vm.onStockFilter(StockStatus.LOW)
        assertEquals(listOf("p4"), vm.state.value.shown.map { it.id })
    }

    @Test
    fun `picked products change together`() {
        val vm = StockViewModel(repository)
        vm.toggle("p1")
        vm.toggle("p2")
        vm.setStock(StockStatus.OUT_OF_STOCK)

        assertEquals(setOf("p1", "p2") to StockStatus.OUT_OF_STOCK, repository.stockCalls.single())
        assertEquals(2, vm.state.value.changed)
        assertTrue(vm.state.value.selected.isEmpty())
        assertEquals(StockStatus.OUT_OF_STOCK, vm.state.value.products.first { it.id == "p1" }.stock)
        assertEquals(StockStatus.LOW, vm.state.value.products.first { it.id == "p4" }.stock)
    }

    @Test
    fun `select all picks what's on screen, twice clears it`() {
        val vm = StockViewModel(repository)
        vm.onQuery("paint")
        vm.toggleAllShown()
        assertEquals(setOf("p2"), vm.state.value.selected)
        vm.toggleAllShown()
        assertTrue(vm.state.value.selected.isEmpty())
    }

    @Test
    fun `a refused change keeps the selection`() {
        val vm = StockViewModel(repository)
        vm.toggle("p1")
        repository.failures["stock"] = AdminError.NOT_ALLOWED
        vm.setStock(StockStatus.LOW)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
        assertEquals(setOf("p1"), vm.state.value.selected)
        assertEquals(StockStatus.IN_STOCK, vm.state.value.products.first { it.id == "p1" }.stock)
    }
}
