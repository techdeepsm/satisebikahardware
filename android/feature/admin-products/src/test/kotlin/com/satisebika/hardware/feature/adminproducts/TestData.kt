package com.satisebika.hardware.feature.adminproducts

import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.ContentStatus
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.StockStatus
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository

internal object TestData {
    val cement = Category("cement", LocalizedText("সিমেন্ট", "Cement"), sortOrder = 10)
    val paint = Category("paint", LocalizedText("রং", "Paint"), sortOrder = 20)

    fun product(id: String, name: String, category: String = "cement", status: ContentStatus = ContentStatus.ACTIVE, stock: StockStatus = StockStatus.IN_STOCK) =
        Product(
            id = id,
            name = LocalizedText("", name),
            categoryId = category,
            unit = LocalizedText("বস্তা", "bag"),
            price = 420.0,
            stock = stock,
            status = status,
            imageUrls = listOf("https://x/$id.jpg"),
        )

    val products = listOf(
        product("p1", "ACC Cement"),
        product("p2", "Asian Paints", category = "paint"),
        product("p3", "Old Putty", status = ContentStatus.ARCHIVED),
    )

    fun auth(permissions: Set<String>) = FakeAdminAuthRepository(
        initial = AdminSession.SignedIn(
            AdminAccount("u1", "a@shop.in", "A", LocalizedText("কর্মী", "Staff"), permissions),
        ),
    )

    val OWNER = setOf(Permissions.PRODUCTS_EDIT, Permissions.PRODUCTS_ARCHIVE, Permissions.STOCK_EDIT)
}
