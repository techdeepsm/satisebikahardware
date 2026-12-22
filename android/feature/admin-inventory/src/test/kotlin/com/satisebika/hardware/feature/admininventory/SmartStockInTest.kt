package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.model.LastCost
import com.satisebika.hardware.core.model.PurchaseLine
import com.satisebika.hardware.core.model.PurchaseMemory
import com.satisebika.hardware.core.model.SupplierLastBill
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

class SmartStockInTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeInventoryRepository(
        listOf(TestData.item("cement", cost = 350.0).copy(barcode = "111"), TestData.item("wire"), TestData.item("tap")),
    ).apply {
        memory = PurchaseMemory(
            lastCosts = mapOf("cement" to LastCost(360.0, LocalDate.of(2026, 12, 1))),
            lastBySupplier = listOf(
                SupplierLastBill("Shree Traders", LocalDate.of(2026, 12, 1), listOf(PurchaseLine("cement", 20.0, 360.0), PurchaseLine("wire", 2.0, 900.0))),
            ),
        )
    }
    private val clock = FakeClock(Instant.parse("2026-12-17T20:00:00Z"))

    private fun viewModel() = StockInViewModel(repository, clock)

    @Test
    fun `each scan adds one and the cost comes from the last bill`() {
        val vm = viewModel()
        assertTrue(vm.onScanned("111"))
        assertTrue(vm.onScanned("111"))
        val line = vm.state.value.lines.single()
        assertEquals("2", line.qty)
        assertEquals("360", line.cost)
        vm.onLineCost("cement", "372")
        assertEquals(12.0, vm.state.value.lines.single().costChange!!, 0.0)
    }

    @Test
    fun `an unknown code asks to make the item`() {
        val vm = viewModel()
        assertFalse(vm.onScanned("999"))
        assertEquals("999", vm.state.value.unknownCode)
        vm.addNewProduct(TestData.item("new").copy(barcode = "999"))
        assertNull(vm.state.value.unknownCode)
        assertEquals(listOf("new"), vm.state.value.lines.map { it.item.id })
    }

    @Test
    fun `the supplier's last bill can be repeated`() {
        val vm = viewModel()
        assertNull(vm.state.value.lastBill)
        vm.onSupplier("shree traders")
        vm.repeatLastBill()
        assertEquals(listOf("cement" to "20", "wire" to "2"), vm.state.value.lines.map { it.item.id to it.qty })
        assertEquals("900", vm.state.value.lines[1].cost)
        assertNull(vm.state.value.lastBill)
    }

    @Test
    fun `lines read from a bill photo are added with their numbers`() {
        val vm = viewModel()
        vm.onBillText("cement 10 360 3600\nrandom words 5")
        val read = vm.state.value.billRead!!
        assertEquals(listOf("cement"), read.map { it.item?.id })
        vm.addBillLines(read)
        assertEquals("10", vm.state.value.lines.single().qty)
        assertNull(vm.state.value.billRead)
    }
}
