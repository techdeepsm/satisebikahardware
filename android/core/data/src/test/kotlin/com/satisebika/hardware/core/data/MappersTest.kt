package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.data.remote.Mappers
import com.satisebika.hardware.core.data.remote.Mappers.toEntity
import com.satisebika.hardware.core.data.remote.Mappers.toModel
import com.satisebika.hardware.core.data.remote.ProductDto
import com.satisebika.hardware.core.data.remote.StoreSettingsDto
import com.satisebika.hardware.core.data.remote.VariantDto
import com.satisebika.hardware.core.model.StockStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class MappersTest {
    @Test
    fun `weekly hours keep good shifts and drop bad ones`() {
        val obj = Json.parseToJsonElement(
            """{"MONDAY":[{"start":"16:30","end":"20:00"},{"start":"08:00","end":"13:30"}],
               "TUESDAY":[{"start":"bad","end":"13:30"}],"NOTADAY":[]}""",
        ).jsonObject
        val hours = Mappers.weeklyHours(obj)
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(16, 30)), hours.getValue(DayOfWeek.MONDAY).map { it.start })
        assertTrue(hours.getValue(DayOfWeek.TUESDAY).isEmpty())
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY), hours.keys)
    }

    @Test
    fun `product round trips through the cache with variants and attributes`() {
        val dto = ProductDto(
            id = "rod",
            categoryId = "construction",
            nameBn = "রড",
            nameEn = "Rod",
            unitBn = "কেজি",
            unitEn = "kg",
            price = 68.5,
            showPrice = true,
            stock = "low",
            imageUrls = listOf("https://example.com/a.jpg"),
            attributes = Json.parseToJsonElement("""{"grade":{"bn":"৫০০ডি","en":"500D"},"maker":"Shyam"}""").jsonObject,
            updatedAt = "2026-12-16T14:00:00.123456+00:00",
        )
        val variants = listOf(
            VariantDto("v12", "rod", "১২ মিমি", "12 mm", sortOrder = 2, stock = "out_of_stock"),
            VariantDto("v8", "rod", "৮ মিমি", "8 mm", sortOrder = 1),
        )
        val product = dto.toEntity(variants).toModel()
        assertEquals(68.5, product.visiblePrice)
        assertEquals(StockStatus.LOW, product.stock)
        assertEquals(listOf("v8", "v12"), product.variants.map { it.id })
        assertEquals(StockStatus.OUT_OF_STOCK, product.variants[1].stock)
        assertEquals("500D", product.attributes.getValue("grade").en)
        assertEquals("Shyam", product.attributes.getValue("maker").bn)
        assertEquals(listOf("https://example.com/a.jpg"), product.imageUrls)
        assertEquals(1_797_429_600L, product.updatedAt.epochSecond)
    }

    @Test
    fun `unknown stock value is treated as in stock`() = assertEquals(StockStatus.IN_STOCK, Mappers.stockOf("whatever"))

    @Test
    fun `settings map holidays and closed today`() {
        val settings = StoreSettingsDto(
            nameBn = "দোকান",
            phone = "+91",
            whatsapp = "+91",
            holidays = listOf("2026-12-25", "not-a-date"),
            closedTodayDate = "2026-12-16",
        ).toModel()
        assertEquals(1, settings.holidays.size)
        assertEquals("2026-12-16", settings.closedTodayDate.toString())
    }
}
