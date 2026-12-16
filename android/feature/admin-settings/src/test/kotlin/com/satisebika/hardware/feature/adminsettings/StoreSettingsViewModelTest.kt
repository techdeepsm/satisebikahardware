package com.satisebika.hardware.feature.adminsettings

import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SettingsProblem
import com.satisebika.hardware.core.model.Shift
import com.satisebika.hardware.core.model.ShiftDraft
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.model.StoreTheme
import com.satisebika.hardware.core.testing.FakeAdminMediaRepository
import com.satisebika.hardware.core.testing.FakeAdminSettingsRepository
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class StoreSettingsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val clock = FakeClock(ContentRules.startOf(today).plusSeconds(10 * 3600))

    private val stored = StoreSettings(
        name = LocalizedText("সতীসেবিকা হার্ডওয়্যার", "Satisebika Hardware"),
        tagline = LocalizedText("", ""),
        address = LocalizedText("বিক্রমপুর", "Bikrampur"),
        phone = "+918967547402",
        whatsapp = "+918967547402",
        weeklyHours = DayOfWeek.entries.associateWith {
            listOf(Shift(LocalTime.of(8, 0), LocalTime.of(13, 30)), Shift(LocalTime.of(16, 30), LocalTime.of(20, 0)))
        },
        holidays = setOf(today.minusDays(3), today.plusDays(10)),
    )
    private val repository = FakeAdminSettingsRepository(stored)
    private val media = FakeAdminMediaRepository()

    private fun viewModel() = StoreSettingsViewModel(repository, media, clock)

    @Test
    fun `loads the settings into the form with nothing changed`() {
        val state = viewModel().state.value
        assertFalse(state.loading)
        assertEquals("Satisebika Hardware", state.draft!!.nameEn)
        assertEquals(2, state.draft!!.weeklyHours.getValue(DayOfWeek.MONDAY).size)
        assertFalse(state.changed)
        assertFalse(state.closedToday)
    }

    @Test
    fun `closed today is stored at once and only for today`() {
        val vm = viewModel()
        vm.setClosedToday(true)
        assertEquals(listOf<LocalDate?>(today), repository.closedTodayCalls)
        assertTrue(vm.state.value.closedToday)
        assertEquals(SettingsMessage.CLOSED_TODAY_ON, vm.state.value.message)
        assertFalse(vm.state.value.changed)

        vm.setClosedToday(false)
        assertEquals(listOf(today, null), repository.closedTodayCalls)
        assertFalse(vm.state.value.closedToday)
    }

    @Test
    fun `a refused closed today switch stays off`() {
        val vm = viewModel()
        repository.failures["closedToday"] = AdminError.NOT_ALLOWED
        vm.setClosedToday(true)
        assertFalse(vm.state.value.closedToday)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.closedTodayError)
    }

    @Test
    fun `closing a day and copying hours to every day`() {
        val vm = viewModel()
        vm.setDayOpen(DayOfWeek.SUNDAY, false)
        assertNull(vm.state.value.draft!!.weeklyHours[DayOfWeek.SUNDAY])
        assertTrue(vm.state.value.changed)

        vm.removeShift(DayOfWeek.MONDAY, 1)
        vm.copyToAllDays(DayOfWeek.MONDAY)
        val hours = vm.state.value.draft!!.weeklyHours
        assertEquals(7, hours.size)
        assertTrue(hours.values.all { it == listOf(ShiftDraft(LocalTime.of(8, 0), LocalTime.of(13, 30))) })

        vm.setDayOpen(DayOfWeek.SUNDAY, false)
        vm.setDayOpen(DayOfWeek.SUNDAY, true)
        assertEquals(2, vm.state.value.draft!!.weeklyHours.getValue(DayOfWeek.SUNDAY).size)
    }

    @Test
    fun `overlapping shifts block saving`() {
        val vm = viewModel()
        vm.setShift(DayOfWeek.TUESDAY, 1, ShiftDraft(LocalTime.of(12, 0), LocalTime.of(20, 0)))
        vm.save()
        assertEquals(setOf(DayOfWeek.TUESDAY), vm.state.value.badDays)
        assertTrue(SettingsProblem.HOURS_INVALID in vm.state.value.problems)
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun `a bad phone number blocks saving`() {
        val vm = viewModel()
        vm.edit { it.copy(phone = "12345") }
        vm.save()
        assertEquals(setOf(SettingsProblem.PHONE_INVALID), vm.state.value.problems)
        assertTrue(vm.state.value.showProblems)
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun `saving drops past holidays and stores language and colours`() {
        val vm = viewModel()
        vm.addHoliday(today.plusDays(2))
        vm.edit { it.copy(defaultLanguage = AppLanguage.EN, theme = StoreTheme.FOREST, phone = "089675 47402") }
        vm.save()
        val draft = repository.saved.single()
        assertEquals(listOf(today.plusDays(2), today.plusDays(10)), draft.holidays)
        val state = vm.state.value
        assertEquals(SettingsMessage.SAVED, state.message)
        assertFalse(state.changed)
        assertEquals(StoreTheme.FOREST, repository.current.theme)
        assertEquals(AppLanguage.EN, repository.current.defaultLanguage)
        assertEquals("+918967547402", repository.current.phone)
    }

    @Test
    fun `a new logo is uploaded to the logo folder`() {
        val vm = viewModel()
        vm.pickLogo("content://picker/9")
        assertEquals("logo", media.uploads.single().second)
        assertTrue(vm.state.value.draft!!.logoUrl!!.isNotBlank())
        assertTrue(vm.state.value.changed)
    }

    @Test
    fun `undo puts the form back`() {
        val vm = viewModel()
        vm.edit { it.copy(nameEn = "Other") }
        vm.discard()
        assertFalse(vm.state.value.changed)
    }

    @Test
    fun `a failed save keeps the changes`() {
        val vm = viewModel()
        vm.edit { it.copy(taglineEn = "Everything for your home") }
        repository.failures["save"] = AdminError.OFFLINE
        vm.save()
        assertEquals(AdminError.OFFLINE, vm.state.value.saveError)
        assertTrue(vm.state.value.changed)
    }
}
