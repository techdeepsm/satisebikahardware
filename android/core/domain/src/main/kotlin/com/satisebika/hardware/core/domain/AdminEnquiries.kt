package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.DashboardStats
import com.satisebika.hardware.core.model.EnquiryFilter
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The enquiries inbox. Every call is checked by the server against the admin's permissions. */
interface AdminEnquiryRepository {
    /** The newest enquiries (up to a few hundred) matching [filter]'s status and period, newest first. */
    suspend fun list(filter: EnquiryFilter): AdminResult<List<AdminEnquiry>>

    suspend fun setStatus(id: String, status: EnquiryStatus): AdminResult<Unit>

    /** A blank note clears it. */
    suspend fun setNote(id: String, note: String): AdminResult<Unit>
}

interface AdminDashboardRepository {
    suspend fun load(): AdminResult<DashboardStats>

    /**
     * Demo login only: empties the demo space and fills it with a fresh month of sample data.
     * The real shop is never touched; the server refuses this for everyone else.
     */
    suspend fun resetDemo(): AdminResult<Unit>
}

object AdminEnquiryRules {
    const val NOTE_MAX = 2000

    /** The first moment the inbox should show for [period], in the shop's time zone. Null means everything. */
    fun since(period: EnquiryPeriod, now: Instant, zone: ZoneId): Instant? {
        val today = now.atZone(zone).toLocalDate()
        return when (period) {
            EnquiryPeriod.TODAY -> today.atStartOfDay(zone).toInstant()
            EnquiryPeriod.WEEK -> today.minusDays(6).atStartOfDay(zone).toInstant()
            EnquiryPeriod.MONTH -> today.minusDays(29).atStartOfDay(zone).toInstant()
            EnquiryPeriod.ALL -> null
        }
    }

    /** Text search on the phone, over the rows the server sent. Bengali and English both work as typed. */
    fun matches(enquiry: AdminEnquiry, query: String): Boolean {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val digits = query.filter { it.isDigit() }
        val haystack = listOfNotNull(enquiry.name, enquiry.productName, enquiry.message, enquiry.quantity, enquiry.internalNote)
            .joinToString(" ")
            .lowercase()
        val phoneHit = digits.length >= 3 && enquiry.phone.contains(digits)
        return phoneHit || words.all { it in haystack }
    }
}

/** Builds the CSV file the admin can share or save. Opens cleanly in Excel and Google Sheets. */
object EnquiryCsv {
    private val header = listOf(
        "created_at", "status", "name", "phone", "product", "quantity", "message", "callback_time", "language", "internal_note",
    )

    fun build(enquiries: List<AdminEnquiry>, zone: ZoneId): String {
        val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone)
        return buildString {
            // A byte-order mark so Excel reads Bengali correctly.
            append('﻿')
            appendLine(header.joinToString(","))
            enquiries.forEach { e ->
                appendLine(
                    listOf(
                        time.format(e.createdAt), e.status.id, e.name, e.phone, e.productName.orEmpty(),
                        e.quantity.orEmpty(), e.message.orEmpty(), e.callbackTime.id, e.language.code, e.internalNote.orEmpty(),
                    ).joinToString(",") { cell(it) },
                )
            }
        }
    }

    private fun cell(value: String): String {
        // A leading = + - @ would run as a formula in a spreadsheet; a quote mark makes it plain text.
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@') && !value.matches(Regex("^\\+91\\d{10}$"))) "'$value" else value
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
