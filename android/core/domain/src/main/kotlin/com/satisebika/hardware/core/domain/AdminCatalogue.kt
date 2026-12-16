package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.CategoryDraft
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.ProductProblem
import com.satisebika.hardware.core.model.StockStatus
import java.math.BigDecimal

/**
 * Products and categories as the admin screens change them. Reads go straight to the server
 * (archived products included) so the admin always sees what is really stored. The server
 * checks every change against the signed-in role.
 */
interface AdminCatalogueRepository {
    /** Every product, archived ones too, in display order. */
    suspend fun products(): AdminResult<List<Product>>

    suspend fun product(id: String): AdminResult<Product>

    /** Adds the product when [ProductDraft.id] is null, otherwise changes it. Returns what was stored. */
    suspend fun saveProduct(draft: ProductDraft): AdminResult<Product>

    suspend fun setProductStatus(id: String, status: ContentStatus): AdminResult<Unit>

    /** Sets the same stock level on several products in one request. */
    suspend fun setStock(ids: Collection<String>, stock: StockStatus): AdminResult<Unit>

    /** Every category, hidden ones too, in display order. */
    suspend fun categories(): AdminResult<List<Category>>

    suspend fun saveCategory(draft: CategoryDraft): AdminResult<Category>

    /** Stores [orderedIds] positions as the categories' display order (10, 20, 30...). */
    suspend fun reorderCategories(orderedIds: List<String>): AdminResult<Unit>

    suspend fun setCategoryHidden(id: String, hidden: Boolean): AdminResult<Unit>
}

/** Photos for products, categories and banners: shrunk on the phone, then stored on the server. */
interface AdminMediaRepository {
    /**
     * Reads the picture at [uri] (a content:// address from the photo picker), shrinks it to at
     * most [ProductRules.PHOTO_MAX_SIDE] pixels and about [ProductRules.PHOTO_TARGET_BYTES], and uploads
     * it under [folder]. Returns the photo's public address.
     */
    suspend fun upload(uri: String, folder: String): AdminResult<String>
}

object ProductRules {
    const val MAX_PHOTOS = 6
    const val PHOTO_MAX_SIDE = 1280
    const val PHOTO_TARGET_BYTES = 200 * 1024
    const val NAME_MAX = 120
    const val DESCRIPTION_MAX = 2000

    /** Blank is no price. Accepts "420", "420.5", "1,250.00". Null when it isn't a valid price. */
    fun parsePrice(text: String): Result<Double?> {
        val clean = text.trim().replace(",", "")
        if (clean.isEmpty()) return Result.success(null)
        val value = clean.toBigDecimalOrNull() ?: return Result.failure(IllegalArgumentException(text))
        if (value.signum() < 0 || value.scale() > 2 || value > BigDecimal("9999999999.99")) {
            return Result.failure(IllegalArgumentException(text))
        }
        return Result.success(value.toDouble())
    }

    fun parseOrder(text: String): Int? = text.trim().ifEmpty { "0" }.toIntOrNull()?.takeIf { it in 0..99_999 }

    fun problems(draft: ProductDraft): Set<ProductProblem> = buildSet {
        if (draft.nameBn.isBlank() && draft.nameEn.isBlank()) add(ProductProblem.NAME_MISSING)
        if (draft.categoryId.isBlank()) add(ProductProblem.CATEGORY_MISSING)
        if (parsePrice(draft.price).isFailure) add(ProductProblem.PRICE_INVALID)
        if (parseOrder(draft.sortOrder) == null) add(ProductProblem.ORDER_INVALID)
        if (draft.imageUrls.size > MAX_PHOTOS) add(ProductProblem.TOO_MANY_PHOTOS)
    }

    fun draftOf(product: Product): ProductDraft = ProductDraft(
        id = product.id,
        nameBn = product.name.bn,
        nameEn = product.name.en,
        descriptionBn = product.description.bn,
        descriptionEn = product.description.en,
        categoryId = product.categoryId,
        brand = product.brand.orEmpty(),
        unitBn = product.unit.bn,
        unitEn = product.unit.en,
        price = product.price?.let { priceText(it) }.orEmpty(),
        showPrice = product.showPrice,
        stock = product.stock,
        featured = product.featured,
        sortOrder = product.sortOrder.toString(),
        imageUrls = product.imageUrls,
        status = product.status,
    )

    /** A new, unsaved copy: same details and photos, marked as a copy, never featured, active. */
    fun duplicate(product: Product): ProductDraft = draftOf(product).copy(
        id = null,
        nameBn = product.name.bn.takeIf { it.isNotBlank() }?.let { "$it (কপি)" }.orEmpty(),
        nameEn = product.name.en.takeIf { it.isNotBlank() }?.let { "$it (copy)" }.orEmpty(),
        featured = false,
        status = ContentStatus.ACTIVE,
    )

    /** 420.0 -> "420", 420.5 -> "420.50". */
    fun priceText(price: Double): String =
        if (price % 1.0 == 0.0) BigDecimal(price).toBigInteger().toString() else BigDecimal(price).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()

    /** Products whose name, brand or category name contains every word of [query]. */
    fun matches(product: Product, categoryName: String?, query: String): Boolean {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = listOfNotNull(product.name.bn, product.name.en, product.brand, categoryName).joinToString(" ").lowercase()
        return words.all { it in haystack }
    }

    /**
     * Picks the JPEG quality for a photo: the best quality whose file fits [targetBytes], or the
     * smallest file when none does. [encode] turns a quality (0-100) into the file's bytes.
     */
    fun compressToTarget(targetBytes: Int, encode: (quality: Int) -> ByteArray): ByteArray {
        var smallest: ByteArray? = null
        for (quality in QUALITY_STEPS) {
            val bytes = encode(quality)
            if (bytes.size <= targetBytes) return bytes
            if (smallest == null || bytes.size < smallest.size) smallest = bytes
        }
        return smallest!!
    }

    private val QUALITY_STEPS = listOf(85, 78, 70, 62, 55, 48, 40)
}

object CategoryRules {
    const val NAME_MAX = 60

    fun isValid(draft: CategoryDraft): Boolean = draft.nameBn.isNotBlank() || draft.nameEn.isNotBlank()

    /** [ids] with the item at [from] moved to [to]. */
    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from !in ids.indices || to !in ids.indices || from == to) return ids
        return ids.toMutableList().apply { add(to, removeAt(from)) }
    }
}
