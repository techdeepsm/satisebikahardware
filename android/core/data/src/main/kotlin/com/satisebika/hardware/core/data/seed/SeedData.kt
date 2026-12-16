package com.satisebika.hardware.core.data.seed

import com.satisebika.hardware.core.model.Category
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.FeatureFlags
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Product
import com.satisebika.hardware.core.model.Shift
import com.satisebika.hardware.core.model.StoreSettings
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * The shop's real starting content, used until the database is connected (phase b)
 * and as the first-launch fallback when there is no network. The owner edits all
 * of it later from admin; nothing here is a placeholder for a secret.
 */
object SeedData {
    private fun t(bn: String, en: String) = LocalizedText(bn, en)

    private val dailyShifts = listOf(
        Shift(LocalTime.of(8, 0), LocalTime.of(13, 30)),
        Shift(LocalTime.of(16, 30), LocalTime.of(20, 0)),
    )

    val storeSettings = StoreSettings(
        name = t("সতীসেবিকা হার্ডওয়্যার স্টোর", "Satisebika Hardware Store"),
        tagline = t(
            "এক ছাদের নিচে নির্মাণ ও চাষাবাদের প্রয়োজনীয় সমস্ত সামগ্রী।",
            "Everything you need for building and farming, under one roof.",
        ),
        address = t(
            "বিক্রমপুর, সিমলাপাল, বাঁকুড়া, পশ্চিমবঙ্গ ৭২২১৫১",
            "Bikrampur, Simlapal, Bankura, West Bengal 722151",
        ),
        phone = "+918967547402",
        whatsapp = "+918967547402",
        weeklyHours = DayOfWeek.entries.associateWith { dailyShifts },
    )

    const val CAT_CONSTRUCTION = "construction"
    const val CAT_SANITARY = "sanitary"
    const val CAT_FARMING = "farming"

    val categories = listOf(
        Category(CAT_CONSTRUCTION, t("নির্মাণ সামগ্রী", "Construction materials"), sortOrder = 1),
        Category(CAT_SANITARY, t("স্যানিটারি ও পাইপ লাইন", "Sanitary & pipeline"), sortOrder = 2),
        Category(CAT_FARMING, t("চাষের যন্ত্রপাতি", "Farming tools"), sortOrder = 3),
    )

    private val bag = t("বস্তা", "bag")
    private val piece = t("পিস", "piece")
    private val set = t("সেট", "set")

    val products = listOf(
        Product("acc-cement", t("ACC সিমেন্ট", "ACC Cement"), categoryId = CAT_CONSTRUCTION, brand = "ACC", unit = bag, featured = true, sortOrder = 1),
        Product("ultratech-cement", t("আলট্রাটেক সিমেন্ট", "UltraTech Cement"), categoryId = CAT_CONSTRUCTION, brand = "UltraTech", unit = bag, featured = true, sortOrder = 2),
        Product("shyam-steel-rod", t("শ্যাম স্টিল রড", "Shyam Steel Rod"), categoryId = CAT_CONSTRUCTION, brand = "Shyam Steel", unit = t("কেজি", "kg"), featured = true, sortOrder = 3),
        Product("stone-chips", t("স্টোন চিপস", "Stone Chips"), categoryId = CAT_CONSTRUCTION, unit = t("সিএফটি", "cft"), sortOrder = 4),
        Product("pan-commode", t("বাথরুমের প্যান ও কমোড", "Bathroom Pan & Commode"), categoryId = CAT_SANITARY, unit = piece, sortOrder = 1),
        Product("water-line-fittings", t("ওয়াটার লাইনের যাবতীয় সরঞ্জাম", "Water Line Fittings"), categoryId = CAT_SANITARY, unit = piece, sortOrder = 2),
        Product("pipe-sanitary", t("পাইপ লাইন ও স্যানিটারি সামগ্রী", "Pipes & Sanitary Goods"), categoryId = CAT_SANITARY, unit = piece, sortOrder = 3),
        Product("water-tank", t("জলের ট্যাঙ্ক", "Water Tank"), categoryId = CAT_SANITARY, unit = piece, featured = true, sortOrder = 4),
        Product("potato-tools", t("আলু চাষের সমস্ত যন্ত্রপাতি", "Potato Farming Tools"), categoryId = CAT_FARMING, unit = set, featured = true, sortOrder = 1),
    )

    /** Every feature on except the example template module. */
    val featureFlags = FeatureFlags(
        listOf(
            FeatureKeys.HOME_BANNERS, FeatureKeys.HOME_CATEGORIES, FeatureKeys.HOME_FEATURED,
            FeatureKeys.HOME_NOTICES, FeatureKeys.HOME_STATUS, FeatureKeys.HOME_CONTACT,
            FeatureKeys.CATALOGUE, FeatureKeys.CATALOGUE_SEARCH, FeatureKeys.CATALOGUE_FILTERS,
            FeatureKeys.PRODUCT_ENQUIRY, FeatureKeys.CONTACT_CALL, FeatureKeys.CONTACT_WHATSAPP,
            FeatureKeys.ENQUIRY, FeatureKeys.STORE_INFO, FeatureKeys.NOTICES_INBOX, FeatureKeys.PUSH,
            FeatureKeys.SETTINGS, FeatureKeys.SETTINGS_THEME, FeatureKeys.SETTINGS_LANGUAGE,
            FeatureKeys.APP_UPDATE, FeatureKeys.DEEP_LINKS, FeatureKeys.ANALYTICS,
        ).associateWith { FeatureFlag(it, enabled = true) } +
            (FeatureKeys.TEMPLATE to FeatureFlag(FeatureKeys.TEMPLATE, enabled = false)) +
            (FeatureKeys.HOME_CUSTOM_BLOCK to FeatureFlag(FeatureKeys.HOME_CUSTOM_BLOCK, enabled = false)),
    )

    val homeSections = listOf(
        HomeSection("s-search", HomeSectionTypes.SEARCH_BAR, sortOrder = 0),
        HomeSection("s-banners", HomeSectionTypes.BANNER_CAROUSEL, sortOrder = 1),
        HomeSection("s-status", HomeSectionTypes.STORE_STATUS, sortOrder = 2),
        HomeSection("s-notices", HomeSectionTypes.NOTICE_STRIP, sortOrder = 3),
        HomeSection("s-categories", HomeSectionTypes.CATEGORY_GRID, sortOrder = 4),
        HomeSection("s-featured", HomeSectionTypes.FEATURED_PRODUCTS, sortOrder = 5, options = mapOf("maxItems" to "8")),
        HomeSection("s-contact", HomeSectionTypes.QUICK_CONTACT, sortOrder = 6),
    )
}
