package com.satisebika.hardware.feature.adminnotices

import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeProblem
import com.satisebika.hardware.core.model.NoticeStyle
import com.satisebika.hardware.core.model.ScheduleState
import com.satisebika.hardware.core.testing.FakeAdminContentRepository
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class NoticesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val clock = FakeClock(ContentRules.startOf(today).plusSeconds(10 * 3600))

    private val repository = FakeAdminContentRepository(
        notices = listOf(
            Notice("holiday", LocalizedText("রবিবার বন্ধ", "Closed on Sunday"), NoticeStyle.WARNING),
            Notice("sale", LocalizedText("ছাড়", "Sale"), endAt = ContentRules.endAfter(today.minusDays(1))),
        ),
    )

    private fun viewModel() = NoticesViewModel(repository, clock)

    @Test
    fun `loads notices with their schedule`() {
        val state = viewModel().state.value
        assertFalse(state.loading)
        assertEquals(listOf("holiday", "sale"), state.notices.map { it.id })
        assertEquals(ScheduleState.LIVE, state.stateOf(state.notices[0]))
        assertEquals(ScheduleState.ENDED, state.stateOf(state.notices[1]))
    }

    @Test
    fun `a failed load shows the error`() {
        repository.failures["notices"] = AdminError.OFFLINE
        val state = viewModel().state.value
        assertEquals(AdminError.OFFLINE, state.error)
    }

    @Test
    fun `switching off shows OFF and a refusal keeps it on`() {
        val vm = viewModel()
        repository.failures["noticeActive"] = AdminError.NOT_ALLOWED
        vm.setActive("holiday", false)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
        assertTrue(vm.state.value.notices.first { it.id == "holiday" }.active)

        vm.setActive("holiday", false)
        val notice = vm.state.value.notices.first { it.id == "holiday" }
        assertEquals(ScheduleState.OFF, vm.state.value.stateOf(notice))
    }

    @Test
    fun `delete waits for the confirm`() {
        val vm = viewModel()
        vm.askDelete("sale")
        assertEquals(2, vm.state.value.notices.size)
        vm.cancelDelete()
        assertNull(vm.state.value.confirmDelete)
        vm.askDelete("sale")
        vm.confirmDelete()
        assertEquals(listOf("holiday"), vm.state.value.notices.map { it.id })
        assertEquals(NoticesMessage.DELETED, vm.state.value.message)
    }

    @Test
    fun `a new notice needs text and goes first`() {
        val vm = viewModel()
        vm.openNew()
        vm.save()
        assertTrue(vm.state.value.showProblems)
        assertEquals(setOf(NoticeProblem.TEXT_MISSING), vm.state.value.problems)
        assertTrue(repository.savedNotices.isEmpty())

        vm.edit { it.copy(textEn = "New stock of pipes", style = NoticeStyle.SUCCESS) }
        vm.save()
        val state = vm.state.value
        assertNull(state.draft)
        assertEquals(NoticesMessage.SAVED, state.message)
        assertEquals("New stock of pipes", state.notices.first().text.en)
        assertEquals(NoticeStyle.SUCCESS, state.notices.first().style)
    }

    @Test
    fun `text is clipped to the limit`() {
        val vm = viewModel()
        vm.openNew()
        vm.edit { it.copy(textBn = "ক".repeat(ContentRules.NOTICE_MAX + 20)) }
        assertEquals(ContentRules.NOTICE_MAX, vm.state.value.draft!!.textBn.length)
    }

    @Test
    fun `reversed dates are refused`() {
        val vm = viewModel()
        vm.openNew()
        vm.edit { it.copy(textEn = "Hello", startDate = today.plusDays(5), endDate = today) }
        vm.save()
        assertTrue(NoticeProblem.DATES_REVERSED in vm.state.value.problems)
        assertTrue(repository.savedNotices.isEmpty())
    }

    @Test
    fun `editing keeps the whole last day`() {
        val vm = viewModel()
        vm.openEdit("sale")
        assertEquals(today.minusDays(1), vm.state.value.draft!!.endDate)
        vm.edit { it.copy(endDate = today.plusDays(2)) }
        vm.save()
        val saved = vm.state.value.notices.first { it.id == "sale" }
        assertEquals(ContentRules.endAfter(today.plusDays(2)), saved.endAt)
        assertEquals(ScheduleState.LIVE, vm.state.value.stateOf(saved))
    }

    @Test
    fun `a failed save keeps the editor open`() {
        val vm = viewModel()
        vm.openEdit("holiday")
        repository.failures["saveNotice"] = AdminError.SERVER
        vm.save()
        assertNotNull(vm.state.value.draft)
        assertEquals(AdminError.SERVER, vm.state.value.saveError)
    }
}
