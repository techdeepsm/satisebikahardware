package com.satisebika.hardware.core.data.remote

import com.satisebika.hardware.core.data.local.CategoryEntity
import com.satisebika.hardware.core.data.local.ProductEntity
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.FeatureFlags
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Notice
import com.satisebika.hardware.core.model.NoticeStyle
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductVariant
import com.satisebika.hardware.core.model.Shift
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.model.StoreTheme
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime

/**
 * Turns server rows into the app's models. Anything malformed (a bad time, an unknown
 * stock value) is skipped or given a safe default, so one bad row never breaks the app.
 */
object Mappers {
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }

    private val strings = ListSerializer(String.serializer())
    private val variantList = ListSerializer(VariantDto.serializer())

    // ---- server rows -> cache rows ----

    fun CategoryDto.toEntity() = CategoryEntity(id, nameBn, nameEn, iconUrl, sortOrder, hidden)

    fun ProductDto.toEntity(variants: List<VariantDto>) = ProductEntity(
        id = id,
        categoryId = categoryId,
        nameBn = nameBn,
        nameEn = nameEn,
        descriptionBn = descriptionBn,
        descriptionEn = descriptionEn,
        brand = brand?.takeIf { it.isNotBlank() },
        unitBn = unitBn,
        unitEn = unitEn,
        price = price,
        showPrice = showPrice,
        stock = stock,
        featured = featured,
        sortOrder = sortOrder,
        status = status,
        updatedAt = updatedAt,
        imageUrlsJson = json.encodeToString(strings, imageUrls),
        attributesJson = attributes.toString(),
        variantsJson = json.encodeToString(variantList, variants.sortedBy { it.sortOrder }),
    )

    // ---- cache rows -> models ----

    fun CategoryEntity.toModel() = Category(id, LocalizedText(nameBn, nameEn), iconUrl, sortOrder, hidden)

    fun ProductEntity.toModel() = Product(
        id = id,
        name = LocalizedText(nameBn, nameEn),
        description = LocalizedText(descriptionBn, descriptionEn),
        categoryId = categoryId,
        brand = brand,
        unit = LocalizedText(unitBn, unitEn),
        price = price,
        showPrice = showPrice,
        stock = stockOf(stock),
        featured = featured,
        sortOrder = sortOrder,
        imageUrls = runCatching { json.decodeFromString(strings, imageUrlsJson) }.getOrDefault(emptyList()),
        attributes = runCatching { attributes(json.parseToJsonElement(attributesJson).jsonObject) }.getOrDefault(emptyMap()),
        variants = runCatching { json.decodeFromString(variantList, variantsJson) }.getOrDefault(emptyList())
            .map { ProductVariant(it.id, LocalizedText(it.labelBn, it.labelEn), it.price, stockOf(it.stock)) },
        status = if (status == "archived") ContentStatus.ARCHIVED else ContentStatus.ACTIVE,
        updatedAt = instant(updatedAt) ?: Instant.EPOCH,
    )

    fun StoreSettingsDto.toModel() = StoreSettings(
        name = LocalizedText(nameBn, nameEn),
        tagline = LocalizedText(taglineBn, taglineEn),
        address = LocalizedText(addressBn, addressEn),
        phone = phone,
        whatsapp = whatsapp,
        latitude = latitude,
        longitude = longitude,
        weeklyHours = weeklyHours(weeklyHours),
        holidays = holidays.mapNotNull { date(it) }.toSet(),
        closedTodayDate = closedTodayDate?.let(::date),
        logoUrl = logoUrl,
        defaultLanguage = AppLanguage.fromCode(defaultLanguage),
        timeZone = timeZone,
        theme = StoreTheme.fromCode(theme),
    )

    fun List<FeatureFlagDto>.toFlags() = FeatureFlags(
        associate { it.key to FeatureFlag(it.key, it.enabled, it.minAppVersion, options(it.options)) },
    )

    fun HomeSectionDto.toModel() = HomeSection(id, type, visible, sortOrder, options(options))

    fun BannerDto.toModel() = Banner(
        id = id,
        imageUrl = imageUrl,
        headline = LocalizedText(headlineBn, headlineEn),
        linkType = when (linkType) {
            "product" -> LinkType.PRODUCT
            "category" -> LinkType.CATEGORY
            else -> LinkType.NONE
        },
        linkId = linkId,
        startAt = instant(startAt),
        endAt = instant(endAt),
        sortOrder = sortOrder,
        active = active,
    )

    fun NoticeDto.toModel() = Notice(
        id = id,
        text = LocalizedText(textBn, textEn),
        style = when (style) {
            "warning" -> NoticeStyle.WARNING
            "success" -> NoticeStyle.SUCCESS
            "alert" -> NoticeStyle.ALERT
            else -> NoticeStyle.INFO
        },
        startAt = instant(startAt),
        endAt = instant(endAt),
        active = active,
    )

    // ---- small helpers ----

    fun stockOf(value: String): StockStatus = when (value) {
        "low" -> StockStatus.LOW
        "out_of_stock" -> StockStatus.OUT_OF_STOCK
        else -> StockStatus.IN_STOCK
    }

    fun instant(value: String?): Instant? =
        value?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }

    private fun date(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

    /** {"MONDAY":[{"start":"08:00","end":"13:30"}]} -> shifts per day; bad entries are dropped. */
    fun weeklyHours(obj: JsonObject): Map<DayOfWeek, List<Shift>> = obj.mapNotNull { (day, value) ->
        val dayOfWeek = runCatching { DayOfWeek.valueOf(day.uppercase()) }.getOrNull() ?: return@mapNotNull null
        val shifts = (value as? JsonArray).orEmpty().mapNotNull { element ->
            runCatching {
                val shift = element.jsonObject
                Shift(
                    LocalTime.parse(shift.getValue("start").jsonPrimitive.content),
                    LocalTime.parse(shift.getValue("end").jsonPrimitive.content),
                )
            }.getOrNull()
        }.sortedBy { it.start }
        dayOfWeek to shifts
    }.toMap()

    /** {"size": {"bn": "১২ মিমি", "en": "12 mm"}} or {"size": "12 mm"}. */
    fun attributes(obj: JsonObject): Map<String, LocalizedText> = obj.mapNotNull { (key, value) ->
        when (value) {
            is JsonObject -> key to LocalizedText(value.text("bn"), value.text("en"))
            is JsonPrimitive -> value.contentOrNull?.let { key to LocalizedText(it, it) }
            else -> null
        }
    }.toMap()

    private fun options(obj: JsonObject): Map<String, String> =
        obj.mapValues { (_, value) -> (value as? JsonPrimitive)?.contentOrNull ?: value.toString() }

    private fun JsonObject.text(key: String): String =
        (get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
}
