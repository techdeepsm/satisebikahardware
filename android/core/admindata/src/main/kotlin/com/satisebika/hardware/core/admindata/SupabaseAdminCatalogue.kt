package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.ProductRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.CategoryDraft
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.ProductDraft
import com.satisebika.hardware.core.model.StockStatus
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import javax.inject.Inject

@Serializable
internal data class AdminProductDto(
    val id: String,
    @SerialName("category_id") val categoryId: String,
    @SerialName("name_bn") val nameBn: String = "",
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
) {
    fun toModel() = Product(
        id = id,
        name = LocalizedText(nameBn, nameEn),
        description = LocalizedText(descriptionBn, descriptionEn),
        categoryId = categoryId,
        brand = brand?.takeIf { it.isNotBlank() },
        unit = LocalizedText(unitBn, unitEn),
        price = price,
        showPrice = showPrice,
        stock = stockOf(stock),
        featured = featured,
        sortOrder = sortOrder,
        imageUrls = imageUrls,
        attributes = attributes.mapNotNull { (key, value) ->
            val text = runCatching { value.jsonObject }.getOrNull() ?: return@mapNotNull null
            key to LocalizedText(
                text["bn"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                text["en"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }.toMap(),
        status = if (status == "archived") ContentStatus.ARCHIVED else ContentStatus.ACTIVE,
        updatedAt = updatedAt?.let { runCatching { parseInstant(it) }.getOrNull() } ?: java.time.Instant.EPOCH,
    )
}

@Serializable
internal data class AdminCategoryDto(
    val id: String,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    @SerialName("icon_url") val iconUrl: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    val hidden: Boolean = false,
) {
    fun toModel() = Category(id, LocalizedText(nameBn, nameEn), iconUrl?.takeIf { it.isNotBlank() }, sortOrder, hidden)
}

internal fun stockOf(id: String): StockStatus = when (id) {
    "low" -> StockStatus.LOW
    "out_of_stock" -> StockStatus.OUT_OF_STOCK
    else -> StockStatus.IN_STOCK
}

internal fun StockStatus.id(): String = when (this) {
    StockStatus.IN_STOCK -> "in_stock"
    StockStatus.LOW -> "low"
    StockStatus.OUT_OF_STOCK -> "out_of_stock"
}

class SupabaseAdminCatalogueRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminCatalogueRepository {

    override suspend fun products(): AdminResult<List<Product>> =
        list("products?select=*&order=sort_order.asc,name_bn.asc&limit=2000", AdminProductDto.serializer()) { it.toModel() }

    override suspend fun product(id: String): AdminResult<Product> =
        when (val result = list("products?select=*&id=eq.${encode(id)}", AdminProductDto.serializer()) { it.toModel() }) {
            is AdminResult.Ok -> result.value.firstOrNull()?.let { AdminResult.Ok(it) } ?: AdminResult.Failed(AdminError.NOT_ALLOWED)
            is AdminResult.Failed -> result
        }

    override suspend fun saveProduct(draft: ProductDraft): AdminResult<Product> {
        val price = ProductRules.parsePrice(draft.price).getOrElse { return AdminResult.Failed(AdminError.NOT_ALLOWED) }
        val order = ProductRules.parseOrder(draft.sortOrder) ?: return AdminResult.Failed(AdminError.NOT_ALLOWED)
        val body = buildJsonObject {
            put("name_bn", JsonPrimitive(draft.nameBn.trim().take(ProductRules.NAME_MAX)))
            put("name_en", JsonPrimitive(draft.nameEn.trim().take(ProductRules.NAME_MAX)))
            put("description_bn", JsonPrimitive(draft.descriptionBn.trim().take(ProductRules.DESCRIPTION_MAX)))
            put("description_en", JsonPrimitive(draft.descriptionEn.trim().take(ProductRules.DESCRIPTION_MAX)))
            put("category_id", JsonPrimitive(draft.categoryId))
            put("brand", draft.brand.trim().ifEmpty { null }?.let { JsonPrimitive(it) } ?: JsonNull)
            put("unit_bn", JsonPrimitive(draft.unitBn.trim()))
            put("unit_en", JsonPrimitive(draft.unitEn.trim()))
            put("price", price?.let { JsonPrimitive(it) } ?: JsonNull)
            put("show_price", JsonPrimitive(draft.showPrice))
            put("stock", JsonPrimitive(draft.stock.id()))
            put("featured", JsonPrimitive(draft.featured))
            put("sort_order", JsonPrimitive(order))
            put("image_urls", JsonArray(draft.imageUrls.take(ProductRules.MAX_PHOTOS).map { JsonPrimitive(it) }))
            // Archiving has its own button and permission, so a save never changes it.
            if (draft.id == null) put("status", JsonPrimitive("active"))
        }.toString()
        val result = if (draft.id == null) {
            rest.insert("products", body)
        } else {
            rest.update("products", "id=eq.${encode(draft.id!!)}", body)
        }
        return firstOf(result, AdminProductDto.serializer()) { it.toModel() }
    }

    override suspend fun setProductStatus(id: String, status: ContentStatus): AdminResult<Unit> {
        val value = if (status == ContentStatus.ARCHIVED) "archived" else "active"
        return rest.update("products", "id=eq.${encode(id)}", """{"status":"$value"}""").unit()
    }

    override suspend fun setStock(ids: Collection<String>, stock: StockStatus): AdminResult<Unit> {
        if (ids.isEmpty()) return AdminResult.Ok(Unit)
        val list = ids.joinToString(",") { "\"" + it.replace("\"", "") + "\"" }
        return when (val result = rest.update("products", "id=in.(${encode(list)})", """{"stock":"${stock.id()}"}""")) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> {
                // Rows this role may not change are skipped by the server; say so rather than claim success.
                val changed = decodeList(result.value, AdminProductDto.serializer())?.size ?: 0
                if (changed < ids.size) AdminResult.Failed(AdminError.NOT_ALLOWED) else AdminResult.Ok(Unit)
            }
        }
    }

    override suspend fun categories(): AdminResult<List<Category>> =
        list("categories?select=*&order=sort_order.asc,name_bn.asc", AdminCategoryDto.serializer()) { it.toModel() }

    override suspend fun saveCategory(draft: CategoryDraft): AdminResult<Category> {
        val body = buildJsonObject {
            put("name_bn", JsonPrimitive(draft.nameBn.trim()))
            put("name_en", JsonPrimitive(draft.nameEn.trim()))
            put("icon_url", draft.iconUrl?.let { JsonPrimitive(it) } ?: JsonNull)
            put("hidden", JsonPrimitive(draft.hidden))
        }
        val result = if (draft.id == null) {
            // New categories go to the end of the list.
            val last = (categories() as? AdminResult.Ok)?.value?.maxOfOrNull { it.sortOrder } ?: 0
            val withOrder = JsonObject(body + ("sort_order" to JsonPrimitive(last + 10)))
            rest.insert("categories", withOrder.toString())
        } else {
            rest.update("categories", "id=eq.${encode(draft.id!!)}", body.toString())
        }
        return firstOf(result, AdminCategoryDto.serializer()) { it.toModel() }
    }

    override suspend fun reorderCategories(orderedIds: List<String>): AdminResult<Unit> {
        orderedIds.forEachIndexed { index, id ->
            val result = rest.update("categories", "id=eq.${encode(id)}", """{"sort_order":${(index + 1) * 10}}""")
            if (result is AdminResult.Failed) return result
        }
        return AdminResult.Ok(Unit)
    }

    override suspend fun setCategoryHidden(id: String, hidden: Boolean): AdminResult<Unit> =
        rest.update("categories", "id=eq.${encode(id)}", """{"hidden":$hidden}""").unit()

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
        runCatching { rest.json.decodeFromString(ListSerializer(serializer), body) }.getOrNull()

    private fun AdminResult<String>.unit(): AdminResult<Unit> = when (this) {
        is AdminResult.Ok -> AdminResult.Ok(Unit)
        is AdminResult.Failed -> this
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
