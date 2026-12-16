package com.satisebika.hardware.feature.adminproducts

import androidx.lifecycle.SavedStateHandle
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.ProductProblem
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.testing.FakeAdminCatalogueRepository
import com.satisebika.hardware.core.testing.FakeAdminMediaRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProductEditViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAdminCatalogueRepository(TestData.products, listOf(TestData.cement, TestData.paint))
    private val media = FakeAdminMediaRepository()

    private fun viewModel(vararg args: Pair<String, String>) =
        ProductEditViewModel(SavedStateHandle(mapOf(*args)), repository, media, TestData.auth(TestData.OWNER))

    @Test
    fun `a new product isn't saved until its name and category are filled`() {
        val vm = viewModel()
        assertEquals(EditMode.NEW, vm.state.value.mode)
        assertEquals(2, vm.state.value.categories.size)
        assertFalse(vm.state.value.shows(ProductProblem.NAME_MISSING))

        vm.save()
        assertTrue(vm.state.value.shows(ProductProblem.NAME_MISSING))
        assertTrue(vm.state.value.shows(ProductProblem.CATEGORY_MISSING))
        assertTrue(repository.savedDrafts.isEmpty())

        vm.edit { it.copy(nameEn = "Binding wire", categoryId = "cement", price = "65.5", stock = StockStatus.LOW) }
        vm.save()
        assertTrue(vm.state.value.done)
        assertNull(repository.savedDrafts.single().id)
        assertEquals(65.5, repository.products.last().price!!, 0.0)
    }

    @Test
    fun `editing loads the product as it is stored`() {
        val vm = viewModel(ProductEditViewModel.ARG_ID to "p2")
        assertEquals(EditMode.EDIT, vm.state.value.mode)
        assertEquals("p2", vm.state.value.draft.id)
        assertEquals("Asian Paints", vm.state.value.draft.nameEn)
        assertEquals("420", vm.state.value.draft.price)

        vm.edit { it.copy(price = "4.205") }
        vm.save()
        assertTrue(vm.state.value.shows(ProductProblem.PRICE_INVALID))
        assertFalse(vm.state.value.done)
    }

    @Test
    fun `a copy saves as a new product`() {
        val vm = viewModel(ProductEditViewModel.ARG_COPY_OF to "p1")
        assertEquals(EditMode.COPY, vm.state.value.mode)
        assertNull(vm.state.value.draft.id)
        assertEquals("ACC Cement (copy)", vm.state.value.draft.nameEn)
        vm.save()
        assertEquals(4, repository.products.size)
    }

    @Test
    fun `a product that can't be read shows a retry`() {
        repository.failures["product"] = AdminError.OFFLINE
        val vm = viewModel(ProductEditViewModel.ARG_ID to "p1")
        assertEquals(AdminError.OFFLINE, vm.state.value.loadError)
        vm.load()
        assertNull(vm.state.value.loadError)
        assertEquals("p1", vm.state.value.draft.id)
    }

    @Test
    fun `photos upload in order and stop at six`() {
        val vm = viewModel()
        vm.addPhotos(List(8) { "content://photo/$it" })
        val urls = vm.state.value.draft.imageUrls
        assertEquals(6, urls.size)
        assertTrue(vm.state.value.droppedPhotos)
        assertEquals(0, vm.state.value.uploading)
        assertEquals(0, vm.state.value.photosLeft)
        assertEquals("content://photo/0", media.uploads.first().first)
        assertEquals("products", media.uploads.first().second)

        vm.makeMain(3)
        assertEquals(urls[3], vm.state.value.draft.imageUrls.first())
        vm.removePhoto(0)
        assertEquals(5, vm.state.value.draft.imageUrls.size)
        assertFalse(urls[3] in vm.state.value.draft.imageUrls)
    }

    @Test
    fun `a photo that fails to upload is reported and skipped`() {
        val vm = viewModel()
        media.failNext = AdminError.BAD_FILE
        vm.addPhotos(listOf("content://bad", "content://good"))
        assertEquals(AdminError.BAD_FILE, vm.state.value.photoError)
        assertEquals(1, vm.state.value.draft.imageUrls.size)
    }

    @Test
    fun `a refused save keeps the form open with the reason`() {
        val vm = viewModel(ProductEditViewModel.ARG_ID to "p1")
        repository.failures["saveProduct"] = AdminError.NOT_ALLOWED
        vm.save()
        assertFalse(vm.state.value.done)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.saveError)
        vm.edit { it.copy(nameEn = "ACC Cement 53") }
        assertNull(vm.state.value.saveError)
    }

    @Test
    fun `long text is cut to fit and order keeps digits only`() {
        val vm = viewModel()
        vm.edit { it.copy(nameEn = "x".repeat(500), sortOrder = "1a2b3") }
        assertEquals(120, vm.state.value.draft.nameEn.length)
        assertEquals("123", vm.state.value.draft.sortOrder)
    }
}
