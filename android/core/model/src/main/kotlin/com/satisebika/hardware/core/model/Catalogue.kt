package com.satisebika.hardware.core.model

import java.time.Instant

enum class StockStatus { IN_STOCK, LOW, OUT_OF_STOCK }

enum class ContentStatus { ACTIVE, ARCHIVED }

data class Category(
    val id: String,
    val name: LocalizedText,
    val iconUrl: String? = null,
    val sortOrder: Int = 0,
    val hidden: Boolean = false,
)

/** A product variant (e.g. a rod in 8mm / 10mm / 12mm). Prices are optional. */
data class ProductVariant(
    val id: String,
    val label: LocalizedText,
    val price: Double? = null,
    val stock: StockStatus = StockStatus.IN_STOCK,
)

data class Product(
    val id: String,
    val name: LocalizedText,
    val description: LocalizedText = LocalizedText.Empty,
    val categoryId: String,
    val brand: String? = null,
    val unit: LocalizedText,
    val price: Double? = null,
    val showPrice: Boolean = false,
    val stock: StockStatus = StockStatus.IN_STOCK,
    val featured: Boolean = false,
    val sortOrder: Int = 0,
    val imageUrls: List<String> = emptyList(),
    /** Free-form attributes (size, thickness, grade, colour...) so new product types need no schema change. */
    val attributes: Map<String, LocalizedText> = emptyMap(),
    val variants: List<ProductVariant> = emptyList(),
    val status: ContentStatus = ContentStatus.ACTIVE,
    val updatedAt: Instant = Instant.EPOCH,
) {
    /** Price is shown only when the owner allows it and a price is set. */
    val visiblePrice: Double? get() = if (showPrice) price else null
}

enum class LinkType { NONE, PRODUCT, CATEGORY }

data class Banner(
    val id: String,
    val imageUrl: String,
    val headline: LocalizedText,
    val linkType: LinkType = LinkType.NONE,
    val linkId: String? = null,
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val sortOrder: Int = 0,
    val active: Boolean = true,
)

enum class NoticeStyle { INFO, WARNING, SUCCESS, ALERT }

data class Notice(
    val id: String,
    val text: LocalizedText,
    val style: NoticeStyle = NoticeStyle.INFO,
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val active: Boolean = true,
)

/** True when [now] is inside the optional start/end window. */
fun isWithinWindow(now: Instant, startAt: Instant?, endAt: Instant?): Boolean =
    (startAt == null || !now.isBefore(startAt)) && (endAt == null || now.isBefore(endAt))
