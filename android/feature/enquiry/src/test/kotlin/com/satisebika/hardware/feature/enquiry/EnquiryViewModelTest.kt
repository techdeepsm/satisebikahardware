package com.satisebika.hardware.feature.enquiry

import androidx.lifecycle.SavedStateHandle
import com.satisebika.hardware.core.domain.EnquiryListItem
import com.satisebika.hardware.core.domain.ObserveContactOptionsUseCase
import com.satisebika.hardware.core.domain.SubmitEnquiryUseCase
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.UserPreferences
import com.satisebika.hardware.core.testing.FakeAppInfo
import com.satisebika.hardware.core.testing.FakeCatalogueRepository
import com.satisebika.hardware.core.testing.FakeClock
import com.satisebika.hardware.core.testing.FakeEnquiryListRepository
import com.satisebika.hardware.core.testing.FakeEnquiryRepository
import com.satisebika.hardware.core.testing.FakeFeatureFlagRepository
import com.satisebika.hardware.core.testing.FakeStoreSettingsRepository
import com.satisebika.hardware.core.testing.FakeUserPreferencesRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import com.satisebika.hardware.core.testing.RecordingAnalyticsTracker
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class EnquiryViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val cement = Product("acc", LocalizedText("ACC সিমেন্ট", "ACC Cement"), categoryId = "construction", unit = LocalizedText("বস্তা", "bag"))
    private val tank = Product("tank", LocalizedText("জলের ট্যাঙ্ক", "Water tank"), categoryId = "sanitary", unit = LocalizedText("টি", "piece"))
    private val catalogue = FakeCatalogueRepository(products = listOf(cement, tank))
    private val repository = FakeEnquiryRepository()
    private val analytics = RecordingAnalyticsTracker()
    private val list = FakeEnquiryListRepository()

    private fun viewModel(productId: String? = null, language: AppLanguage = AppLanguage.BN) = EnquiryViewModel(
        savedState = SavedStateHandle(mapOf<String, Any?>(Routes.ARG_PRODUCT_ID to productId)),
        catalogue = catalogue,
        list = list,
        settings = FakeStoreSettingsRepository(),
        contactOptions = ObserveContactOptionsUseCase(FakeFeatureFlagRepository(FeatureKeys.ENQUIRY), FakeAppInfo()),
        preferences = FakeUserPreferencesRepository(UserPreferences(language = language)),
        submitEnquiry = SubmitEnquiryUseCase(repository, FakeClock(Instant.ofEpochMilli(5))),
        enquiries = repository,
        analytics = analytics,
    )

    @Test
    fun `opening from a product puts it on the list once`() = runTest {
        viewModel(productId = "acc")
        viewModel(productId = "acc")
        assertEquals(listOf(EnquiryListItem("acc", 1)), list.state.value)
    }

    @Test
    fun `the stepper changes quantity and never goes below one`() = runTest {
        list.state.value = listOf(EnquiryListItem("acc", 1))
        val vm = viewModel()
        vm.decrease("acc")
        assertEquals(1, list.state.value.single().quantity)
        vm.increase("acc")
        vm.increase("acc")
        assertEquals(3, vm.rows.value.single().quantity)
        vm.remove("acc")
        assertTrue(vm.rows.value.isEmpty())
    }

    @Test
    fun `an empty list with no note shows what to fix and sends nothing`() = runTest {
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
    fun `one product is sent with its quantity and the list is cleared`() = runTest {
        list.state.value = listOf(EnquiryListItem("acc", 50))
        val vm = viewModel()
        vm.onName("Ramesh")
        vm.onPhone("89675 47402")
        vm.onCallbackTime(CallbackTime.EVENING)
        vm.submit()
        vm.submit()

        assertEquals(true, vm.state.value.sent)
        with(repository.submitted.single()) {
            assertEquals("acc", productId)
            assertEquals("ACC সিমেন্ট", productName)
            assertEquals("50 বস্তা", quantity)
            assertEquals("+918967547402", phone)
            assertEquals(CallbackTime.EVENING, callbackTime)
        }
        assertEquals("enquiry_submitted", analytics.events.single().name)
        assertTrue(list.state.value.isEmpty())
    }

    @Test
    fun `several products go as one enquiry that lists each line`() = runTest {
        list.state.value = listOf(EnquiryListItem("acc", 20), EnquiryListItem("tank", 1))
        val vm = viewModel(language = AppLanguage.EN)
        vm.onName("Ramesh")
        vm.onPhone("8967547402")
        vm.onMessage("Need by Friday")
        vm.submit()

        with(repository.submitted.single()) {
            assertNull(productId)
            assertEquals("ACC Cement, Water tank", productName)
            assertEquals("2 items", quantity)
            assertEquals("Need by Friday\n\n• ACC Cement × 20 bag\n• Water tank × 1 piece", message)
        }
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

    @Test
    fun `the WhatsApp message lists the products`() = runTest {
        list.state.value = listOf(EnquiryListItem("acc", 2))
        val vm = viewModel()
        val text = vm.whatsappText(AppLanguage.EN)
        assertTrue(text.contains("• ACC Cement × 2 bag"))
    }
}
