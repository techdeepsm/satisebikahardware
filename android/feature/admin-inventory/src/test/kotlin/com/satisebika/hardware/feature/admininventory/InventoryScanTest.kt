package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class InventoryScanTest {
    @get:Rule val mainRule = MainDispatcherRule()

    @Test
    fun `a scan finds the one product and fills the search`() {
        val repository = FakeInventoryRepository(listOf(TestData.item("cement").copy(barcode = "SB00001"), TestData.item("tap")))
        val vm = InventoryViewModel(repository, TestData.auth(Permissions.STOCK_EDIT))
        assertEquals("cement", vm.onScanned("sb00001")?.id)
        assertEquals("sb00001", vm.state.value.query)
        assertNull(vm.onScanned("NOPE"))
    }
}
