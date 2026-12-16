package com.satisebika.hardware.core.model

/** A product as typed into the admin form. [id] is null for a new product. Text fields are kept as typed. */
data class ProductDraft(
    val id: String? = null,
    val nameBn: String = "",
    val nameEn: String = "",
    val descriptionBn: String = "",
    val descriptionEn: String = "",
    val categoryId: String = "",
    val brand: String = "",
    val unitBn: String = "",
    val unitEn: String = "",
    /** As typed: "420", "420.50" or blank for no price. */
    val price: String = "",
    val showPrice: Boolean = false,
    val stock: StockStatus = StockStatus.IN_STOCK,
    val featured: Boolean = false,
    /** As typed; blank means 0. Lower shows first. */
    val sortOrder: String = "",
    val imageUrls: List<String> = emptyList(),
    val status: ContentStatus = ContentStatus.ACTIVE,
)

enum class ProductProblem { NAME_MISSING, CATEGORY_MISSING, PRICE_INVALID, ORDER_INVALID, TOO_MANY_PHOTOS }

/** A category as typed into the admin form. [id] is null for a new category. */
data class CategoryDraft(
    val id: String? = null,
    val nameBn: String = "",
    val nameEn: String = "",
    val iconUrl: String? = null,
    val hidden: Boolean = false,
)
