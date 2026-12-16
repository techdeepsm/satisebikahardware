package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.model.Enquiry
import com.satisebika.hardware.core.model.EnquiryDraft
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EnquiryRulesTest {
    private val good = EnquiryDraft(name = "Ramesh", phone = "89675 47402", productName = "ACC Cement", quantity = "50")

    @Test
    fun `a filled-in form has no problems`() {
        assertTrue(EnquiryRules.problems(good).isEmpty())
    }

    @Test
    fun `name and phone are required and the phone must be a mobile number`() {
        assertEquals(
            mapOf(EnquiryField.NAME to EnquiryProblem.REQUIRED, EnquiryField.PHONE to EnquiryProblem.REQUIRED),
            EnquiryRules.problems(good.copy(name = "  ", phone = "")),
        )
        assertEquals(
            mapOf(EnquiryField.PHONE to EnquiryProblem.INVALID_PHONE),
            EnquiryRules.problems(good.copy(phone = "12345")),
        )
    }

    @Test
    fun `without a product the message is required`() {
        assertEquals(
            mapOf(EnquiryField.MESSAGE to EnquiryProblem.REQUIRED),
            EnquiryRules.problems(good.copy(productName = "", message = " ")),
        )
    }

    @Test
    fun `long text is refused`() {
        val problems = EnquiryRules.problems(good.copy(message = "x".repeat(501), quantity = "9".repeat(41)))
        assertEquals(EnquiryProblem.TOO_LONG, problems[EnquiryField.MESSAGE])
        assertEquals(EnquiryProblem.TOO_LONG, problems[EnquiryField.QUANTITY])
    }

    @Test
    fun `submitting trims the text and stores the phone as +91`() = runBlocking {
        val kept = mutableListOf<Enquiry>()
        val repository = object : EnquiryRepository {
            override suspend fun submit(enquiry: Enquiry): Boolean { kept += enquiry; return false }
            override fun observeWaitingCount(): Flow<Int> = flowOf(kept.size)
            override fun requestSend() = Unit
        }
        val useCase = SubmitEnquiryUseCase(repository, AppClock { Instant.ofEpochMilli(1_000) })

        val result = useCase(good.copy(name = " Ramesh ", phone = "০৮৯৬৭৫৪৭৪০২", message = "  "))

        result as SubmitEnquiryResult.Accepted
        assertEquals(false, result.sent)
        with(kept.single()) {
            assertEquals("Ramesh", name)
            assertEquals("+918967547402", phone)
            assertEquals(null, message)
            assertEquals(1_000L, createdAtMillis)
        }
    }
}
