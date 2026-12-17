package com.satisebika.hardware.feature.adminproducts

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.testing.FakeAdminCatalogueRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProductsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAdminCatalogueRepository(TestData.products, listOf(TestData.cement, TestData.paint))

    private fun viewModel(permissions: Set<String> = TestData.OWNER) = ProductsViewModel(repository, TestData.auth(permissions))

    @Test
    fun `active products show first, archived ones behind their chip`() {
        val vm = viewModel()
        assertFalse(vm.state.value.loading)
        assertEquals(listOf("p1", "p2"), vm.state.value.shown.map { it.id })
        assertEquals(1, vm.state.value.archivedCount)
        vm.onShowArchived(true)
        assertEquals(listOf("p3"), vm.state.value.shown.map { it.id })
    }

    @Test
    fun `a category chip narrows the list and counts follow the search`() {
        val vm = viewModel()
        assertEquals(mapOf("cement" to 1, "paint" to 1), vm.state.value.categoryCounts)
        assertEquals(2, vm.state.value.activeCount)
        vm.onCategory("paint")
        assertEquals(listOf("p2"), vm.state.value.shown.map { it.id })
        vm.onCategory("paint")
        assertNull(vm.state.value.category)
        vm.onQuery("ACC")
        assertEquals(mapOf("cement" to 1), vm.state.value.categoryCounts)
        assertEquals(1, vm.state.value.searchedCount)
    }

    @Test
    fun `search also matches the category name`() {
        val vm = viewModel()
        vm.onQuery("রং")
        assertEquals(listOf("p2"), vm.state.value.shown.map { it.id })
    }

    @Test
    fun `staff without archive rights can't archive`() {
        val vm = viewModel(Permissions.STAFF_DEFAULT)
        assertTrue(vm.state.value.canEdit)
        assertFalse(vm.state.value.canArchive)
        vm.setArchived("p1", true)
        assertEquals(ContentStatus.ACTIVE, repository.products.first { it.id == "p1" }.status)
    }

    @Test
    fun `archiving moves the product and says so once`() {
        val vm = viewModel()
        vm.setArchived("p1", true)
        assertEquals(listOf("p2"), vm.state.value.shown.map { it.id })
        assertEquals(ProductsNotice.ARCHIVED, vm.state.value.notice)
        vm.noticeShown()
        assertNull(vm.state.value.notice)

        vm.onShowArchived(true)
        vm.setArchived("p1", false)
        assertEquals(ProductsNotice.RESTORED, vm.state.value.notice)
        assertEquals(listOf("p3"), vm.state.value.shown.map { it.id })
    }

    @Test
    fun `a refused archive keeps the product where it was`() {
        val vm = viewModel()
        repository.failures["status"] = AdminError.NOT_ALLOWED
        vm.setArchived("p1", true)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
        assertEquals(listOf("p1", "p2"), vm.state.value.shown.map { it.id })
    }

    @Test
    fun `a failed load shows the error and a retry fixes it`() {
        repository.failures["products"] = AdminError.OFFLINE
        val vm = viewModel()
        assertEquals(AdminError.OFFLINE, vm.state.value.error)
        vm.refresh()
        assertNull(vm.state.value.error)
        assertEquals(2, vm.state.value.shown.size)
    }

    @Test
    fun `coming back from the editor shows a new product`() {
        val vm = viewModel()
        repository.products += TestData.product("p9", "Binding wire")
        vm.reloadQuietly()
        assertTrue(vm.state.value.shown.any { it.id == "p9" })
    }
}
