package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.BannerDto
import com.satisebika.hardware.core.data.remote.Mappers
import com.satisebika.hardware.core.data.remote.Mappers.toModel
import com.satisebika.hardware.core.data.remote.NoticeDto
import com.satisebika.hardware.core.domain.AdminContentRepository
import com.satisebika.hardware.core.domain.ContentRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.BannerDraft
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeDraft
import com.satisebika.hardware.core.model.NoticeStyle
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.net.URLEncoder
import java.time.LocalDate
import javax.inject.Inject

/** Banners and notices for the admin screens, read and changed with the admin's token. */
class SupabaseAdminContentRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminContentRepository {

    override suspend fun banners(): AdminResult<List<Banner>> =
        list("banners?select=*&order=sort_order.asc,id.asc&limit=200", BannerDto.serializer()) { it.toModel() }

    override suspend fun saveBanner(draft: BannerDraft): AdminResult<Banner> {
        val linkId = draft.linkId?.takeIf { draft.linkType != LinkType.NONE && it.isNotBlank() }
        val body = buildJsonObject {
            put("image_url", JsonPrimitive(draft.imageUrl.orEmpty()))
            put("headline_bn", JsonPrimitive(draft.headlineBn.trim()))
            put("headline_en", JsonPrimitive(draft.headlineEn.trim()))
            put("link_type", JsonPrimitive(if (linkId == null) "none" else draft.linkType.id()))
            put("link_id", linkId?.let(::JsonPrimitive) ?: JsonNull)
            put("start_at", startOf(draft.startDate))
            put("end_at", endAfter(draft.endDate))
            put("active", JsonPrimitive(draft.active))
        }
        val result = if (draft.id == null) {
            // New banners go to the end of the carousel.
            val last = (banners() as? AdminResult.Ok)?.value?.maxOfOrNull { it.sortOrder } ?: 0
            rest.insert("banners", JsonObject(body + ("sort_order" to JsonPrimitive(last + 10))).toString())
        } else {
            rest.update("banners", "id=eq.${encode(draft.id!!)}", body.toString())
        }
        return firstOf(result, BannerDto.serializer()) { it.toModel() }
    }

    override suspend fun setBannerActive(id: String, active: Boolean): AdminResult<Unit> =
        rest.update("banners", "id=eq.${encode(id)}", """{"active":$active}""").unit()

    override suspend fun reorderBanners(orderedIds: List<String>): AdminResult<Unit> {
        orderedIds.forEachIndexed { index, id ->
            val result = rest.update("banners", "id=eq.${encode(id)}", """{"sort_order":${(index + 1) * 10}}""")
            if (result is AdminResult.Failed) return result
        }
        return AdminResult.Ok(Unit)
    }

    override suspend fun deleteBanner(id: String): AdminResult<Unit> =
        rest.delete("banners", "id=eq.${encode(id)}").unit()

    override suspend fun notices(): AdminResult<List<Notice>> =
        list("notices?select=*&order=updated_at.desc,id.asc&limit=200", NoticeDto.serializer()) { it.toModel() }

    override suspend fun saveNotice(draft: NoticeDraft): AdminResult<Notice> {
        val body = buildJsonObject {
            put("text_bn", JsonPrimitive(draft.textBn.trim()))
            put("text_en", JsonPrimitive(draft.textEn.trim()))
            put("style", JsonPrimitive(draft.style.id()))
            put("start_at", startOf(draft.startDate))
            put("end_at", endAfter(draft.endDate))
            put("active", JsonPrimitive(draft.active))
        }
        val result = if (draft.id == null) {
            rest.insert("notices", body.toString())
        } else {
            rest.update("notices", "id=eq.${encode(draft.id!!)}", body.toString())
        }
        return firstOf(result, NoticeDto.serializer()) { it.toModel() }
    }

    override suspend fun setNoticeActive(id: String, active: Boolean): AdminResult<Unit> =
        rest.update("notices", "id=eq.${encode(id)}", """{"active":$active}""").unit()

    override suspend fun deleteNotice(id: String): AdminResult<Unit> =
        rest.delete("notices", "id=eq.${encode(id)}").unit()

    private fun startOf(date: LocalDate?): JsonElement =
        date?.let { JsonPrimitive(ContentRules.startOf(it).toString()) } ?: JsonNull

    private fun endAfter(date: LocalDate?): JsonElement =
        date?.let { JsonPrimitive(ContentRules.endAfter(it).toString()) } ?: JsonNull

    private suspend fun <D, M> list(query: String, serializer: KSerializer<D>, map: (D) -> M): AdminResult<List<M>> =
        when (val result = rest.get(query)) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> decodeList(result.value, serializer)?.let { rows -> AdminResult.Ok(rows.map(map)) }
                ?: AdminResult.Failed(AdminError.SERVER)
        }

    private fun <D, M> firstOf(result: AdminResult<String>, serializer: KSerializer<D>, map: (D) -> M): AdminResult<M> =
        when (result) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> decodeList(result.value, serializer)?.firstOrNull()?.let { AdminResult.Ok(map(it)) }
                ?: AdminResult.Failed(AdminError.SERVER)
        }

    private fun <D> decodeList(body: String, serializer: KSerializer<D>): List<D>? =
        runCatching { Mappers.json.decodeFromString(ListSerializer(serializer), body) }.getOrNull()

    private fun AdminResult<String>.unit(): AdminResult<Unit> = when (this) {
        is AdminResult.Ok -> AdminResult.Ok(Unit)
        is AdminResult.Failed -> this
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

internal fun LinkType.id(): String = when (this) {
    LinkType.NONE -> "none"
    LinkType.PRODUCT -> "product"
    LinkType.CATEGORY -> "category"
}

internal fun NoticeStyle.id(): String = when (this) {
    NoticeStyle.INFO -> "info"
    NoticeStyle.WARNING -> "warning"
    NoticeStyle.SUCCESS -> "success"
    NoticeStyle.ALERT -> "alert"
}
