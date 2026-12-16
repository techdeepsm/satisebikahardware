package com.satisebika.hardware.feature.enquiry

import androidx.lifecycle.SavedStateHandle
import com.satisebika.hardware.core.domain.SubmitEnquiryUseCase
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.UserPreferences
import com.satisebika.hardware.core.testing.FakeCatalogueRepository
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.FakeEnquiryRepository
import com.satisebika.hardware.core.testing.FakeUserPreferencesRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import com.satisebika.hardware.core.testing.RecordingAnalyticsTracker
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class EnquiryViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val catalogue = FakeCatalogueRepository(
        products = listOf(Product("acc", LocalizedText("ACC সিমেন্ট", "ACC Cement"), categoryId = "construction", unit = LocalizedText("বস্তা", "bag"))),
    )
    private val repository = FakeEnquiryRepository()
    private val analytics = RecordingAnalyticsTracker()

    private fun viewModel(productId: String? = null, language: AppLanguage = AppLanguage.BN) = EnquiryViewModel(
        savedState = SavedStateHandle(mapOf<String, Any?>(Routes.ARG_PRODUCT_ID to productId)),
        catalogue = catalogue,
        preferences = FakeUserPreferencesRepository(UserPreferences(language = language)),
        submitEnquiry = SubmitEnquiryUseCase(repository, FakeClock(Instant.ofEpochMilli(5))),
        enquiries = repository,
        analytics = analytics,
    )

    @Test
    fun `opening from a product fills in its name in the customer's language`() = runTest {
        val vm = viewModel(productId = "acc", language = AppLanguage.EN)
        assertEquals("ACC Cement", vm.state.value.draft.productName)
        assertTrue(vm.state.value.productLocked)
    }

    @Test
    fun `an incomplete form shows what to fix and sends nothing`() = runTest {
        val vm = viewModel()
        vm.onPhone("123")
        vm.submit()
        val problems = vm.state.value.problems
        assertEquals(EnquiryProblem.REQUIRED, problems[EnquiryField.NAME])
        assertEquals(EnquiryProblem.INVALID_PHONE, problems[EnquiryField.PHONE])
        assertEquals(EnquiryProblem.REQUIRED, problems[EnquiryField.MESSAGE])
        assertTrue(repository.submitted.isEmpty())

        vm.onName("R")
        assertFalse(EnquiryField.NAME in vm.state.value.problems)
    }

    @Test
    fun `a complete form is sent once and reported`() = runTest {
        val vm = viewModel(productId = "acc")
        vm.onName("Ramesh")
        vm.onPhone("89675 47402")
        vm.onQuantity("50 bags")
        vm.onCallbackTime(CallbackTime.EVENING)
        vm.submit()
        vm.submit()

        assertEquals(true, vm.state.value.sent)
        with(repository.submitted.single()) {
            assertEquals("acc", productId)
            assertEquals("ACC সিমেন্ট", productName)
            assertEquals("+918967547402", phone)
            assertEquals(CallbackTime.EVENING, callbackTime)
        }
        assertEquals("enquiry_submitted", analytics.events.single().name)
    }

    @Test
    fun `offline the enquiry is kept and the screen says so`() = runTest {
        repository.online = false
        val vm = viewModel()
        vm.onName("Ramesh")
        vm.onPhone("8967547402")
        vm.onMessage("Do you have 2 inch PVC pipe?")
        vm.submit()
        assertEquals(false, vm.state.value.sent)
        assertEquals(1, repository.waiting.value)
    }
}
