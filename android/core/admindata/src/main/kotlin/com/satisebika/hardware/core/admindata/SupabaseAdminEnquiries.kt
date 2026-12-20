package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.domain.AdminDashboardRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRules
import com.satisebika.hardware.core.model.AdminEnquiry
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.DashboardStats
import com.satisebika.hardware.core.model.DayCount
import com.satisebika.hardware.core.model.EnquiryFilter
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.LowStockItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@Serializable
internal data class AdminEnquiryDto(
    val id: String,
    val name: String,
    val phone: String,
    @SerialName("product_id") val productId: String? = null,
    @SerialName("product_name") val productName: String? = null,
    val quantity: String? = null,
    val message: String? = null,
    @SerialName("callback_time") val callbackTime: String = "any",
    val language: String = "bn",
    val status: String = "new",
    @SerialName("internal_note") val internalNote: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toModel() = AdminEnquiry(
        id = id,
        name = name,
        phone = phone,
        productId = productId,
        productName = productName,
        quantity = quantity,
        message = message,
        callbackTime = CallbackTime.fromId(callbackTime),
        language = AppLanguage.fromCode(language),
        status = EnquiryStatus.fromId(status),
        internalNote = internalNote,
        createdAt = parseInstant(createdAt),
        updatedAt = parseInstant(updatedAt ?: createdAt),
    )
}

/** PostgREST writes timestamps as "2026-12-16T10:00:00.123+00:00". */
internal fun parseInstant(text: String): Instant =
    runCatching { java.time.OffsetDateTime.parse(text).toInstant() }.getOrElse { Instant.parse(text) }

class SupabaseAdminEnquiryRepository @Inject constructor(
    private val rest: AdminRestClient,
    private val clock: AppClock,
) : AdminEnquiryRepository {

    override suspend fun list(filter: EnquiryFilter): AdminResult<List<AdminEnquiry>> {
        val query = buildString {
            append("enquiries?select=*&order=created_at.desc&limit=").append(LIMIT)
            filter.status?.let { append("&status=eq.").append(it.id) }
            AdminEnquiryRules.since(filter.period, clock.now(), SHOP_ZONE)?.let {
                append("&created_at=gte.").append(URLEncoder.encode(it.toString(), "UTF-8"))
            }
        }
        return when (val result = rest.get(query)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> decode(result.value)
                ?.map { it.toModel() }
                ?.filter { AdminEnquiryRules.matches(it, filter.query) }
                ?.let { AdminResult.Ok(it) }
                ?: AdminResult.Failed(AdminError.SERVER)
        }
    }

    override suspend fun setStatus(id: String, status: EnquiryStatus): AdminResult<Unit> =
        patch(id, buildJsonObject { put("status", JsonPrimitive(status.id)) }.toString())

    override suspend fun setNote(id: String, note: String): AdminResult<Unit> {
        val clean = note.trim().take(AdminEnquiryRules.NOTE_MAX)
        val value = if (clean.isEmpty()) JsonNull else JsonPrimitive(clean)
        return patch(id, buildJsonObject { put("internal_note", value) }.toString())
    }

    private suspend fun patch(id: String, body: String): AdminResult<Unit> =
        when (val result = rest.update("enquiries", "id=eq.${URLEncoder.encode(id, "UTF-8")}", body)) {
            is AdminResult.Ok -> AdminResult.Ok(Unit)
            is AdminResult.Failed -> result
        }

    private fun decode(body: String): List<AdminEnquiryDto>? =
        runCatching { rest.json.decodeFromString(ListSerializer(AdminEnquiryDto.serializer()), body) }.getOrNull()

    private companion object {
        const val LIMIT = 500
        val SHOP_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}

@Serializable
internal data class DashboardDto(
    @SerialName("enquiries_today") val enquiriesToday: Int = 0,
    @SerialName("enquiries_week") val enquiriesWeek: Int = 0,
    @SerialName("enquiries_new") val enquiriesNew: Int = 0,
    @SerialName("enquiries_contacted") val enquiriesContacted: Int = 0,
    @SerialName("enquiries_closed_week") val enquiriesClosedWeek: Int = 0,
    @SerialName("products_active") val productsActive: Int = 0,
    @SerialName("products_low") val productsLow: Int = 0,
    @SerialName("products_out") val productsOut: Int = 0,
    @SerialName("top_enquired") val topEnquired: List<TopItem> = emptyList(),
    @SerialName("enquiries_waiting") val enquiriesWaiting: Int = 0,
    @SerialName("week_days") val weekDays: List<Day> = emptyList(),
    @SerialName("low_stock") val lowStock: List<Low> = emptyList(),
) {
    @Serializable
    data class TopItem(val name: String, val count: Int)

    @Serializable
    data class Day(val day: String, val count: Int = 0)

    @Serializable
    data class Low(
        val id: String,
        @SerialName("category_id") val categoryId: String? = null,
        @SerialName("name_bn") val nameBn: String = "",
        @SerialName("name_en") val nameEn: String = "",
        val stock: String = "low",
    )
}

class SupabaseAdminDashboardRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminDashboardRepository {
    override suspend fun resetDemo(): AdminResult<Unit> {
        // Only ever asked of the demo space, so a real admin can't call it by mistake.
        if (!rest.isDemo) return AdminResult.Failed(AdminError.NOT_ALLOWED)
        return when (val result = rest.rpc("reset_demo")) {
            is AdminResult.Ok -> AdminResult.Ok(Unit)
            is AdminResult.Failed -> result
        }
    }

    override suspend fun load(): AdminResult<DashboardStats> = when (val result = rest.rpc("admin_dashboard")) {
        is AdminResult.Failed -> result
        is AdminResult.Ok -> runCatching { rest.json.decodeFromString(DashboardDto.serializer(), result.value) }
            .getOrNull()
            ?.let { d ->
                AdminResult.Ok(
                    DashboardStats(
                        enquiriesToday = d.enquiriesToday,
                        enquiriesWeek = d.enquiriesWeek,
                        enquiriesNew = d.enquiriesNew,
                        enquiriesContacted = d.enquiriesContacted,
                        enquiriesClosedWeek = d.enquiriesClosedWeek,
                        productsActive = d.productsActive,
                        productsLow = d.productsLow,
                        productsOut = d.productsOut,
                        topEnquired = d.topEnquired.map { it.name to it.count },
                        enquiriesWaiting = d.enquiriesWaiting,
                        // A day the phone can't read is left out rather than failing the whole dashboard.
                        week = d.weekDays.mapNotNull { day ->
                            runCatching { LocalDate.parse(day.day) }.getOrNull()?.let { DayCount(it, day.count) }
                        },
                        lowStock = d.lowStock.map {
                            LowStockItem(
                                id = it.id,
                                categoryId = it.categoryId,
                                name = LocalizedText(bn = it.nameBn, en = it.nameEn),
                                outOfStock = it.stock == "out_of_stock",
                            )
                        },
                    ),
                )
            }
            ?: AdminResult.Failed(AdminError.SERVER)
    }
}
