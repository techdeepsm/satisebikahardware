package com.satisebika.hardware.feature.adminsales

import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NewSaleScanTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val items = FakeItems(
        listOf(
            TestData.item("cement", qty = 3.0).copy(barcode = "SB00001"),
            TestData.item("tap", qty = 0.0).copy(barcode = "SB00002"),
        ),
    )

    private fun viewModel() = NewSaleViewModel(FakeSalesRepository(), items, TestData.auth(setOf(Permissions.SALES_CREATE)))

    @Test
    fun `a scan adds the product, a second scan adds one more`() {
        val vm = viewModel()
        vm.onScanned("sb00001")
        assertEquals("1", vm.state.value.lines.single().qty)
        assertEquals("420", vm.state.value.lines.single().price)
        vm.onScanned("SB00001")
        assertEquals("2", vm.state.value.lines.single().qty)
        assertNull(vm.state.value.scanMiss)
    }

    @Test
    fun `unknown and sold out codes add nothing`() {
        val vm = viewModel()
        vm.onScanned("XYZ")
        assertEquals(ScanMiss.NOT_FOUND, vm.state.value.scanMiss)
        assertEquals("XYZ", vm.state.value.scanCode)
        vm.onScanned("SB00002")
        assertEquals(ScanMiss.OUT_OF_STOCK, vm.state.value.scanMiss)
        assertTrue(vm.state.value.lines.isEmpty())
    }
}
