package com.satisebika.hardware.feature.adminenquiries

import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import com.satisebika.hardware.core.testing.FakeAdminEnquiryRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class EnquiriesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private fun enquiry(id: String, name: String, status: EnquiryStatus, minutesAgo: Long) = AdminEnquiry(
        id = id,
        name = name,
        phone = "+9189675474$id",
        productId = null,
        productName = "Cement $id",
        quantity = null,
        message = null,
        callbackTime = CallbackTime.ANY,
        language = AppLanguage.BN,
        status = status,
        internalNote = null,
        createdAt = Instant.parse("2026-12-16T10:00:00Z").minusSeconds(minutesAgo * 60),
        updatedAt = Instant.parse("2026-12-16T10:00:00Z"),
    )

    private fun account(permissions: Set<String>) = AdminAccount(
        userId = "u1",
        email = "a@shop.in",
        displayName = "A",
        roleName = LocalizedText("কর্মী", "Staff"),
        permissions = permissions,
    )

    private val repository = FakeAdminEnquiryRepository(
        listOf(
            enquiry("01", "Rina", EnquiryStatus.NEW, 5),
            enquiry("02", "Bapi", EnquiryStatus.CONTACTED, 50),
            enquiry("03", "Sona", EnquiryStatus.CLOSED, 500),
        ),
    )

    private fun viewModel(permissions: Set<String> = Permissions.STAFF_DEFAULT) = EnquiriesViewModel(
        repository,
        FakeAdminAuthRepository(initial = AdminSession.SignedIn(account(permissions))),
    )

    @Test
    fun `the inbox opens newest first with the role's rights`() {
        val vm = viewModel()
        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(listOf("01", "02", "03"), state.shown.map { it.id })
        assertTrue(state.canManage)
        assertFalse(state.canExport)
        assertNull(vm.csv())
    }

    @Test
    fun `the period asks the server again, the status narrows on the phone`() {
        val vm = viewModel()
        val requests = repository.filters.size
        vm.onStatusFilter(EnquiryStatus.NEW)
        assertEquals(requests, repository.filters.size)
        assertEquals(listOf("01"), vm.state.value.shown.map { it.id })

        vm.onPeriod(EnquiryPeriod.TODAY)
        assertEquals(listOf("01"), vm.state.value.shown.map { it.id })
        assertNull(repository.filters.last().status)
        assertEquals(EnquiryPeriod.TODAY, repository.filters.last().period)
    }

    @Test
    fun `status chips count every status, with the search applied`() {
        val vm = viewModel()
        val counts = vm.state.value.counts
        assertEquals(3, vm.state.value.matching)
        assertEquals(vm.state.value.all.count { it.status == EnquiryStatus.NEW }, counts[EnquiryStatus.NEW] ?: 0)
        vm.onQuery("bapi")
        assertEquals(1, vm.state.value.matching)
    }

    @Test
    fun `a list enquiry splits into its items and the customer's note`() {
        val message = "Please send by Friday\n\n• ACC Cement × 10 bag\n• Pipe 1 inch × 4"
        assertEquals(
            listOf(EnquiryItem("ACC Cement", "10 bag"), EnquiryItem("Pipe 1 inch", "4")),
            EnquiryItems.items(message),
        )
        assertEquals("Please send by Friday", EnquiryItems.note(message))
        assertNull(EnquiryItems.note("• Tap × 1"))
        assertTrue(EnquiryItems.items("Just a question").isEmpty())
    }

    @Test
    fun `search narrows the list without another request`() {
        val vm = viewModel()
        val requests = repository.filters.size
        vm.onQuery("bapi")
        assertEquals(listOf("02"), vm.state.value.shown.map { it.id })
        assertEquals(requests, repository.filters.size)
    }

    @Test
    fun `changing the status updates the row and keeps the sheet open`() {
        val vm = viewModel()
        vm.onStatusFilter(EnquiryStatus.NEW)
        vm.open("01")

        vm.setStatus(EnquiryStatus.CONTACTED)

        assertEquals(EnquiryStatus.CONTACTED, vm.state.value.selected?.status)
        // It no longer fits the "New" filter, so it leaves the list behind the sheet.
        assertTrue(vm.state.value.shown.isEmpty())
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun `a staff member without manage rights cannot change anything`() {
        val vm = viewModel(setOf(Permissions.ENQUIRIES_VIEW))
        vm.open("01")
        vm.setStatus(EnquiryStatus.CLOSED)
        vm.onNoteChange("called")
        vm.saveNote()

        assertEquals(EnquiryStatus.NEW, repository.items.first { it.id == "01" }.status)
        assertNull(repository.items.first { it.id == "01" }.internalNote)
    }

    @Test
    fun `a note is saved trimmed and a failure is shown`() {
        val vm = viewModel()
        vm.open("02")
        vm.onNoteChange("  wants 20 bags  ")
        vm.saveNote()
        assertTrue(vm.state.value.noteSaved)
        assertEquals("wants 20 bags", vm.state.value.selected?.internalNote)
        assertFalse(vm.state.value.noteChanged)

        repository.failNext = AdminError.OFFLINE
        vm.onNoteChange("wants 25 bags")
        vm.saveNote()
        assertEquals(AdminError.OFFLINE, vm.state.value.actionError)
        assertEquals("wants 20 bags", vm.state.value.selected?.internalNote)
    }

    @Test
    fun `a failed refresh keeps the list already shown`() {
        val vm = viewModel()
        repository.failNext = AdminError.OFFLINE
        vm.refresh()
        assertEquals(AdminError.OFFLINE, vm.state.value.error)
        assertEquals(3, vm.state.value.shown.size)
        assertFalse(vm.state.value.refreshing)
    }

    @Test
    fun `the CSV holds only the enquiries on screen`() {
        val vm = viewModel(Permissions.STAFF_DEFAULT + Permissions.ENQUIRIES_EXPORT)
        vm.onQuery("rina")
        val csv = vm.csv()!!
        assertEquals(2, csv.trim().lines().size)
        assertTrue(csv.contains("Rina"))
    }

    @Test
    fun `the WhatsApp reply greets the customer in their language`() {
        assertEquals(
            "নমস্কার Rina, সতীসেবিকা হার্ডওয়্যার থেকে লিখছি। আপনার \"Cement\" জিজ্ঞাসার বিষয়ে।",
            EnquiriesStrings.whatsappReply(AppLanguage.BN, "Rina", "Cement"),
        )
        assertEquals("Hello, this is Satisebika Hardware.", EnquiriesStrings.whatsappReply(AppLanguage.EN, " ", null))
    }
}
