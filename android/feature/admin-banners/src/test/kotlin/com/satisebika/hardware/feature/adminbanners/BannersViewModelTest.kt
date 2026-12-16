package com.satisebika.hardware.feature.adminbanners

import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.BannerProblem
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ScheduleState
import com.satisebika.hardware.core.testing.FakeAdminCatalogueRepository
import com.satisebika.hardware.core.testing.FakeAdminContentRepository
import com.satisebika.hardware.core.testing.FakeAdminMediaRepository
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class BannersViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val clock = FakeClock(ContentRules.startOf(today).plusSeconds(10 * 3600))

    private val content = FakeAdminContentRepository(
        banners = listOf(
            Banner("winter", "https://media.test/banners/1.jpg", LocalizedText("শীতের ছাড়", "Winter offer"), sortOrder = 10),
            Banner("paint", "https://media.test/banners/2.jpg", LocalizedText("নতুন রং", "New paint"), LinkType.CATEGORY, "paint", sortOrder = 20),
            Banner(
                "later", "https://media.test/banners/3.jpg", LocalizedText("", ""),
                startAt = ContentRules.startOf(today.plusDays(3)), sortOrder = 30,
            ),
        ),
    )
    private val catalogue = FakeAdminCatalogueRepository(
        products = listOf(
            Product(id = "tap", name = LocalizedText("কল", "Tap"), categoryId = "sanitary", unit = LocalizedText.Empty),
            Product(id = "old", name = LocalizedText("পুরনো", "Old"), categoryId = "sanitary", unit = LocalizedText.Empty, status = ContentStatus.ARCHIVED),
        ),
        categories = listOf(Category("paint", LocalizedText("রং", "Paint")), Category("sanitary", LocalizedText("স্যানিটারি", "Sanitary"))),
    )
    private val media = FakeAdminMediaRepository()

    private fun viewModel() = BannersViewModel(content, catalogue, media, clock)

    private fun BannersViewModel.ids() = state.value.banners.map { it.id }

    @Test
    fun `loads banners and only active products as targets`() {
        val state = viewModel().state.value
        assertFalse(state.loading)
        assertEquals(listOf("winter", "paint", "later"), state.banners.map { it.id })
        assertEquals(listOf("tap"), state.products.map { it.id })
        assertEquals("Paint", state.targetName(LinkType.CATEGORY, "paint")?.en)
        assertEquals(ScheduleState.LIVE, state.stateOf(state.banners[0]))
        assertEquals(ScheduleState.SCHEDULED, state.stateOf(state.banners[2]))
    }

    @Test
    fun `moving a banner stores the new order and a refusal puts it back`() {
        val vm = viewModel()
        vm.move("paint", -1)
        assertEquals(listOf("paint", "winter", "later"), vm.ids())
        assertEquals(listOf("paint", "winter", "later"), content.reorders.single())

        content.failures["reorder"] = AdminError.NOT_ALLOWED
        vm.move("later", -1)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
        assertEquals("later", vm.ids().last())
    }

    @Test
    fun `switching a banner off shows it as off`() {
        val vm = viewModel()
        vm.setActive("winter", false)
        val winter = vm.state.value.banners.first { it.id == "winter" }
        assertEquals(ScheduleState.OFF, vm.state.value.stateOf(winter))
        assertFalse(content.banners.first { it.id == "winter" }.active)
    }

    @Test
    fun `deleting waits for the question to be answered`() {
        val vm = viewModel()
        vm.askDelete("winter")
        assertEquals(3, content.banners.size)
        vm.cancelDelete()
        assertNull(vm.state.value.confirmDelete)
        assertEquals(3, content.banners.size)

        vm.askDelete("winter")
        vm.confirmDelete()
        assertEquals(listOf("paint", "later"), vm.ids())
        assertEquals(BannersNotice.DELETED, vm.state.value.notice)
    }

    @Test
    fun `a new banner needs a picture and a target for its link`() {
        val vm = viewModel()
        vm.openNew()
        vm.setLinkType(LinkType.PRODUCT)
        vm.save()
        assertTrue(vm.state.value.showProblems)
        assertEquals(setOf(BannerProblem.IMAGE_MISSING, BannerProblem.LINK_MISSING), vm.state.value.problems)
        assertTrue(content.savedBanners.isEmpty())

        vm.pickPicture("content://photo/1")
        assertEquals("content://photo/1" to "banners", media.uploads.single())
        vm.setLinkTarget("tap")
        vm.edit { it.copy(headlineEn = "Taps 10% off", startDate = today, endDate = today.plusDays(6)) }
        vm.save()

        val saved = content.banners.last()
        assertEquals("https://media.test/banners/1.jpg", saved.imageUrl)
        assertEquals(LinkType.PRODUCT, saved.linkType)
        assertEquals("tap", saved.linkId)
        assertEquals(40, saved.sortOrder)
        assertNull(vm.state.value.draft)
        assertEquals(BannersNotice.SAVED, vm.state.value.notice)
    }

    @Test
    fun `changing the link type clears the old target`() {
        val vm = viewModel()
        vm.openEdit("paint")
        assertEquals("paint", vm.state.value.draft?.linkId)
        vm.setLinkType(LinkType.PRODUCT)
        assertNull(vm.state.value.draft?.linkId)
        vm.setLinkType(LinkType.NONE)
        vm.save()
        assertEquals(LinkType.NONE, content.banners.first { it.id == "paint" }.linkType)
    }

    @Test
    fun `an end day before the first day is refused`() {
        val vm = viewModel()
        vm.openEdit("winter")
        vm.edit { it.copy(startDate = today, endDate = today.minusDays(1)) }
        vm.save()
        assertTrue(BannerProblem.DATES_REVERSED in vm.state.value.problems)
        assertTrue(content.savedBanners.isEmpty())
    }

    @Test
    fun `editing keeps the banner's dates as whole days`() {
        val vm = viewModel()
        vm.openEdit("winter")
        vm.edit { it.copy(startDate = today, endDate = today) }
        vm.save()
        vm.openEdit("winter")
        assertEquals(today, vm.state.value.draft?.startDate)
        assertEquals(today, vm.state.value.draft?.endDate)
    }

    @Test
    fun `a failed save keeps the editor open with the reason`() {
        val vm = viewModel()
        vm.openEdit("winter")
        content.failures["saveBanner"] = AdminError.OFFLINE
        vm.save()
        assertEquals(AdminError.OFFLINE, vm.state.value.saveError)
        assertEquals("winter", vm.state.value.draft?.id)
    }
}
