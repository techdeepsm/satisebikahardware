package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.common.OpenStatus
import com.satisebika.hardware.core.common.StoreHours
import com.satisebika.hardware.core.data.seed.SeedData
import com.satisebika.hardware.core.model.FeatureKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime
import java.time.ZoneId

class SeedDataTest {
    @Test
    fun `seed has the three categories and nine items from the brief`() {
        assertEquals(3, SeedData.categories.size)
        assertEquals(9, SeedData.products.size)
        val categoryIds = SeedData.categories.map { it.id }.toSet()
        assertTrue(SeedData.products.all { it.categoryId in categoryIds })
        assertTrue(SeedData.products.all { it.name.bn.isNotBlank() && it.name.en.isNotBlank() })
    }

    @Test
    fun `template feature is off and catalogue is on`() {
        assertFalse(SeedData.featureFlags.isActive(FeatureKeys.TEMPLATE, appVersionCode = 1))
        assertTrue(SeedData.featureFlags.isActive(FeatureKeys.CATALOGUE, appVersionCode = 1))
    }

    @Test
    fun `shop is open at 9 am and closed at 3 pm india time`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val morning = ZonedDateTime.of(2026, 12, 16, 9, 0, 0, 0, zone).toInstant()
        val afternoon = ZonedDateTime.of(2026, 12, 16, 15, 0, 0, 0, zone).toInstant()
        assertTrue(StoreHours.statusAt(SeedData.storeSettings, morning) is OpenStatus.Open)
        assertTrue(StoreHours.statusAt(SeedData.storeSettings, afternoon) is OpenStatus.Closed)
    }
}
