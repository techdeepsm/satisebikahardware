package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LabelsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeInventoryRepository(
        listOf(
            TestData.item("cement").copy(barcode = "SB00001"),
            TestData.item("wire").copy(barcode = null),
            TestData.item("tap").copy(barcode = "SB00002"),
        ),
    )

    @Test
    fun `only products with a barcode are offered, one copy each`() {
        val state = LabelsViewModel(repository).state.value
        assertEquals(listOf("cement", "tap"), state.items.map { it.id })
        assertEquals(2, state.labelCount)
    }

    @Test
    fun `copies repeat a product and clearing removes it`() {
        val vm = LabelsViewModel(repository)
        vm.more("cement")
        vm.more("cement")
        vm.toggle("tap")
        assertEquals(listOf("cement", "cement", "cement"), vm.state.value.picked.map { it.id })
        vm.fewer("cement")
        vm.fewer("cement")
        vm.fewer("cement")
        assertEquals(0, vm.state.value.labelCount)
        vm.selectAll()
        assertEquals(2, vm.state.value.labelCount)
        vm.selectNone()
        assertEquals(0, vm.state.value.labelCount)
    }
}
