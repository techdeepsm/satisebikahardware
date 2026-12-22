package com.satisebika.hardware.core.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/* Rows exactly as Supabase returns them (snake_case). Mapped to the app's models in Mappers.kt. */

@Serializable
data class StoreSettingsDto(
    @SerialName("name_bn") val nameBn: String,
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("tagline_bn") val taglineBn: String = "",
    @SerialName("tagline_en") val taglineEn: String = "",
    @SerialName("address_bn") val addressBn: String = "",
    @SerialName("address_en") val addressEn: String = "",
    val phone: String,
    val whatsapp: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("weekly_hours") val weeklyHours: JsonObject = JsonObject(emptyMap()),
    val holidays: List<String> = emptyList(),
    @SerialName("closed_today_date") val closedTodayDate: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("default_language") val defaultLanguage: String = "bn",
    @SerialName("time_zone") val timeZone: String = "Asia/Kolkata",
    val theme: String = "classic",
)

@Serializable
data class CategoryDto(
    val id: String,
    @SerialName("name_bn") val nameBn: String,
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("icon_url") val iconUrl: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    val hidden: Boolean = false,
)

@Serializable
data class ProductDto(
    val id: String,
    @SerialName("category_id") val categoryId: String,
    @SerialName("name_bn") val nameBn: String,
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("description_bn") val descriptionBn: String = "",
    @SerialName("description_en") val descriptionEn: String = "",
    val brand: String? = null,
    @SerialName("unit_bn") val unitBn: String = "",
    @SerialName("unit_en") val unitEn: String = "",
    val price: Double? = null,
    @SerialName("show_price") val showPrice: Boolean = false,
    val stock: String = "in_stock",
    val featured: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("image_urls") val imageUrls: List<String> = emptyList(),
    val attributes: JsonObject = JsonObject(emptyMap()),
    val status: String = "active",
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class VariantDto(
    val id: String,
    @SerialName("product_id") val productId: String,
    @SerialName("label_bn") val labelBn: String,
    @SerialName("label_en") val labelEn: String = "",
    val price: Double? = null,
    val stock: String = "in_stock",
    @SerialName("sort_order") val sortOrder: Int = 0,
)

@Serializable
data class BannerDto(
    val id: String,
    @SerialName("image_url") val imageUrl: String,
    @SerialName("headline_bn") val headlineBn: String = "",
    @SerialName("headline_en") val headlineEn: String = "",
    @SerialName("link_type") val linkType: String = "none",
    @SerialName("link_id") val linkId: String? = null,
    @SerialName("start_at") val startAt: String? = null,
    @SerialName("end_at") val endAt: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    val active: Boolean = true,
)

@Serializable
data class NoticeDto(
    val id: String,
    @SerialName("text_bn") val textBn: String,
    @SerialName("text_en") val textEn: String = "",
    val style: String = "info",
    @SerialName("start_at") val startAt: String? = null,
    @SerialName("end_at") val endAt: String? = null,
    val active: Boolean = true,
)

@Serializable
data class FeatureFlagDto(
    val key: String,
    val enabled: Boolean = false,
    @SerialName("min_app_version") val minAppVersion: Int = 0,
    val options: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class HomeSectionDto(
    val id: String,
    val type: String,
    val visible: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0,
    val options: JsonObject = JsonObject(emptyMap()),
)

/** Everything one refresh downloads. */
data class RemoteSnapshot(
    val settings: StoreSettingsDto?,
    val categories: List<CategoryDto>,
    val products: List<ProductDto>,
    val variants: List<VariantDto>,
    val banners: List<BannerDto>,
    val notices: List<NoticeDto>,
    val flags: List<FeatureFlagDto>,
    val sections: List<HomeSectionDto>,
    val contentVersion: Long? = null,
)

@Serializable
data class ContentVersionDto(val version: Long)

/** One row of public.enquiries as the phone sends it. Status and timestamps are set by the server. */
@Serializable
data class EnquiryDto(
    val id: String,
    val name: String,
    val phone: String,
    @SerialName("product_id") val productId: String?,
    @SerialName("product_name") val productName: String?,
    val quantity: String?,
    val message: String?,
    @SerialName("callback_time") val callbackTime: String,
    val language: String,
    @SerialName("created_on_device") val createdOnDevice: String,
)

@Serializable
data class RelatedProductDto(@SerialName("product_id") val productId: String)
