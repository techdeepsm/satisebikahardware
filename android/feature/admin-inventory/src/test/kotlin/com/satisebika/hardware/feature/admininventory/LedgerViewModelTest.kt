package com.satisebika.hardware.feature.admininventory

import androidx.lifecycle.SavedStateHandle
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.StockAdjustKind
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LedgerViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeInventoryRepository(
        listOf(TestData.item("cement", qty = 10.0, cost = 350.0), TestData.item("putty", tracked = false, qty = 0.0)),
    )

    private fun viewModel(id: String = "cement", permissions: Set<String> = setOf(Permissions.STOCK_EDIT)) =
        LedgerViewModel(SavedStateHandle(mapOf(LedgerViewModel.ARG_ID to id)), repository, TestData.auth(*permissions.toTypedArray()))

    @Test
    fun `a count starts from the current count and saves the new one`() {
        val vm = viewModel()
        vm.openAdjust(StockAdjustKind.COUNT)
        assertEquals("10", vm.state.value.adjust!!.qty)
        vm.onAdjustQty("8")
        vm.saveAdjust()
        assertNull(vm.state.value.adjust)
        assertTrue(vm.state.value.saved)
        assertEquals(8.0, vm.state.value.ledger!!.item.qty, 0.0)
    }

    @Test
    fun `counting a product that wasn't counted starts it`() {
        val vm = viewModel("putty")
        vm.openAdjust(StockAdjustKind.COUNT)
        assertEquals("", vm.state.value.adjust!!.qty)
        vm.onAdjustQty("0")
        vm.saveAdjust()
        assertTrue(vm.state.value.ledger!!.item.tracked)
        assertEquals(StockStatus.OUT_OF_STOCK, vm.state.value.ledger!!.item.stock)
    }

    @Test
    fun `damage needs a quantity above zero`() {
        val vm = viewModel()
        vm.openAdjust(StockAdjustKind.DAMAGE)
        vm.onAdjustQty("0")
        vm.saveAdjust()
        assertTrue(vm.state.value.adjust!!.qtyError)
        assertTrue(repository.adjustments.isEmpty())
        vm.onAdjustQty("2")
        vm.saveAdjust()
        assertEquals(8.0, vm.state.value.ledger!!.item.qty, 0.0)
    }

    @Test
    fun `an adjustment may take stock away`() {
        val vm = viewModel()
        vm.openAdjust(StockAdjustKind.ADJUST)
        vm.onAdjustQty("-3")
        vm.saveAdjust()
        assertEquals(-3.0, repository.adjustments.single().third, 0.0)
    }

    @Test
    fun `a refused change keeps the form open with the reason`() {
        val vm = viewModel()
        vm.openAdjust(StockAdjustKind.RETURN)
        vm.onAdjustQty("1")
        repository.failNext = AdminError.NOT_ALLOWED
        vm.saveAdjust()
        val form = vm.state.value.adjust!!
        assertFalse(form.saving)
        assertEquals(AdminError.NOT_ALLOWED, form.error)
        assertEquals("refused", form.detail)
    }

    @Test
    fun `settings save the low level and barcode, and cost only for roles that see costs`() {
        val staff = viewModel()
        staff.openSettings()
        staff.onReorder("4")
        staff.onBarcode(" SB00009 ")
        staff.onCost("999")
        staff.saveSettings()
        val saved = staff.state.value.ledger!!.item
        assertEquals(4.0, saved.reorderLevel, 0.0)
        assertEquals("SB00009", saved.barcode)
        assertEquals(350.0, saved.avgCost!!, 0.0)

        val owner = viewModel("cement", setOf(Permissions.STOCK_EDIT, Permissions.REPORTS_VIEW))
        owner.openSettings()
        owner.onCost("1.234")
        owner.saveSettings()
        assertTrue(owner.state.value.settings!!.costError)
        owner.onCost("380")
        owner.saveSettings()
        assertEquals(380.0, owner.state.value.ledger!!.item.avgCost!!, 0.0)
    }
}
