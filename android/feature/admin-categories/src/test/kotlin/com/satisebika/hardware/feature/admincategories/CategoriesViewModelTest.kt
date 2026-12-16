package com.satisebika.hardware.feature.admincategories

import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.testing.FakeAdminCatalogueRepository
import com.satisebika.hardware.core.testing.FakeAdminMediaRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CategoriesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAdminCatalogueRepository(
        categories = listOf(
            Category("cement", LocalizedText("সিমেন্ট", "Cement"), sortOrder = 10),
            Category("paint", LocalizedText("রং", "Paint"), sortOrder = 20),
            Category("pipes", LocalizedText("পাইপ", "Pipes"), sortOrder = 30, hidden = true),
        ),
    )
    private val media = FakeAdminMediaRepository()

    private fun viewModel() = CategoriesViewModel(repository, media)

    private fun CategoriesViewModel.ids() = state.value.categories.map { it.id }

    @Test
    fun `moving a category stores the whole new order`() {
        val vm = viewModel()
        vm.move("paint", -1)
        assertEquals(listOf("paint", "cement", "pipes"), vm.ids())
        assertEquals(listOf("paint", "cement", "pipes"), repository.reorders.single())

        vm.move("paint", -1)
        assertEquals(1, repository.reorders.size)
    }

    @Test
    fun `a refused move puts the list back`() {
        val vm = viewModel()
        repository.failures["reorder"] = AdminError.NOT_ALLOWED
        vm.move("cement", 1)
        assertEquals(listOf("cement", "paint", "pipes"), vm.ids())
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
    }

    @Test
    fun `hiding and showing a category`() {
        val vm = viewModel()
        vm.setHidden("cement", true)
        assertTrue(vm.state.value.categories.first { it.id == "cement" }.hidden)
        vm.setHidden("pipes", false)
        assertFalse(repository.categories.first { it.id == "pipes" }.hidden)
    }

    @Test
    fun `a new category needs a name and lands at the end`() {
        val vm = viewModel()
        vm.openNew()
        vm.save()
        assertTrue(vm.state.value.showProblems)
        assertTrue(vm.state.value.nameMissing)

        vm.edit { it.copy(nameEn = "Electricals") }
        vm.pickIcon("content://icon")
        assertEquals("categories", media.uploads.single().second)
        vm.save()

        assertNull(vm.state.value.draft)
        assertTrue(vm.state.value.saved)
        val added = vm.state.value.categories.last()
        assertEquals("Electricals", added.name.en)
        assertEquals("https://media.test/categories/1.jpg", added.iconUrl)
    }

    @Test
    fun `editing keeps the category's place`() {
        val vm = viewModel()
        vm.openEdit("paint")
        assertEquals("Paint", vm.state.value.draft?.nameEn)
        vm.edit { it.copy(nameEn = "Paints") }
        vm.removeIcon()
        vm.save()
        assertEquals(listOf("cement", "paint", "pipes"), vm.ids())
        assertEquals("Paints", vm.state.value.categories[1].name.en)
    }

    @Test
    fun `a failed save keeps the sheet open`() {
        val vm = viewModel()
        vm.openEdit("cement")
        repository.failures["saveCategory"] = AdminError.OFFLINE
        vm.save()
        assertEquals(AdminError.OFFLINE, vm.state.value.saveError)
        assertEquals("cement", vm.state.value.draft?.id)
    }
}
