package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.FeatureSwitch
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SettingsProblem
import com.satisebika.hardware.core.model.ShiftDraft
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.model.StoreSettingsDraft
import java.time.DayOfWeek
import java.time.LocalDate

/** The shop's one settings row, for the Store settings screen. */
interface AdminSettingsRepository {
    suspend fun settings(): AdminResult<StoreSettings>

    suspend fun save(draft: StoreSettingsDraft): AdminResult<StoreSettings>

    /** Marks the shop closed for [date] only, or clears the mark with null. */
    suspend fun setClosedToday(date: LocalDate?): AdminResult<Unit>
}

/** The feature switches, for the Owner's Features screen. */
interface AdminFeaturesRepository {
    suspend fun flags(): AdminResult<List<FeatureFlag>>

    suspend fun setEnabled(key: String, enabled: Boolean): AdminResult<Unit>
}

object SettingsRules {
    const val NAME_MAX = 60
    const val TAGLINE_MAX = 120
    const val ADDRESS_MAX = 200
    const val HOLIDAYS_MAX = 60

    fun draftOf(settings: StoreSettings) = StoreSettingsDraft(
        nameBn = settings.name.bn,
        nameEn = settings.name.en,
        taglineBn = settings.tagline.bn,
        taglineEn = settings.tagline.en,
        addressBn = settings.address.bn,
        addressEn = settings.address.en,
        phone = settings.phone,
        whatsapp = settings.whatsapp,
        weeklyHours = settings.weeklyHours.mapValues { (_, shifts) -> shifts.map { ShiftDraft(it.start, it.end) } }
            .filterValues { it.isNotEmpty() },
        holidays = settings.holidays.sorted(),
        logoUrl = settings.logoUrl,
        defaultLanguage = settings.defaultLanguage,
        theme = settings.theme,
    )

    /** A 10-digit Indian mobile number, with or without +91, spaces or dashes. */
    fun phoneValid(text: String): Boolean = normalisePhone(text) != null

    /** "+91 89675 47402", "08967547402" or "8967547402" all become "+918967547402"; anything else is null. */
    fun normalisePhone(text: String): String? {
        val digits = text.filter { it.isDigit() }
        val local = when {
            digits.length == 10 -> digits
            digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
            digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
            else -> return null
        }
        return if (local.first() in '6'..'9') "+91$local" else null
    }

    /** Days whose shifts end before they start or overlap each other. */
    fun badDays(hours: Map<DayOfWeek, List<ShiftDraft>>): Set<DayOfWeek> = hours.filter { (_, shifts) ->
        val sorted = shifts.sortedBy { it.start }
        sorted.any { !it.end.isAfter(it.start) } || sorted.zipWithNext().any { (a, b) -> b.start.isBefore(a.end) }
    }.keys

    fun problems(draft: StoreSettingsDraft): Set<SettingsProblem> = buildSet {
        if (draft.nameBn.isBlank() && draft.nameEn.isBlank()) add(SettingsProblem.NAME_MISSING)
        if (!phoneValid(draft.phone)) add(SettingsProblem.PHONE_INVALID)
        if (!phoneValid(draft.whatsapp)) add(SettingsProblem.WHATSAPP_INVALID)
        if (badDays(draft.weeklyHours).isNotEmpty()) add(SettingsProblem.HOURS_INVALID)
    }

    /** Gives every day the same shifts as [from]. */
    fun copyToAllDays(draft: StoreSettingsDraft, from: DayOfWeek): StoreSettingsDraft {
        val shifts = draft.weeklyHours[from].orEmpty()
        return draft.copy(weeklyHours = if (shifts.isEmpty()) emptyMap() else DayOfWeek.entries.associateWith { shifts })
    }

    fun addHoliday(draft: StoreSettingsDraft, date: LocalDate): StoreSettingsDraft =
        draft.copy(holidays = (draft.holidays + date).distinct().sorted().takeLast(HOLIDAYS_MAX))

    /** Past holidays are dropped when saving; they no longer matter. */
    fun upcomingHolidays(holidays: List<LocalDate>, today: LocalDate): List<LocalDate> =
        holidays.filter { !it.isBefore(today) }.distinct().sorted()

    /**
     * The switches the Owner may change, in the order shown. Keys that are not built yet
     * (custom home block, templates) are left out so they can't be switched on half-made.
     */
    val SWITCHES: List<Pair<String, Pair<LocalizedText, LocalizedText>>> = listOf(
        FeatureKeys.HOME_BANNERS to (tr("হোমে ব্যানার", "Banners on home") to tr("হোম পাতার উপরের ছবিগুলো।", "The sliding pictures at the top of home.")),
        FeatureKeys.HOME_STATUS to (tr("খোলা/বন্ধ অবস্থা", "Open or closed status") to tr("দোকান এখন খোলা কিনা দেখায়।", "Shows whether the shop is open now.")),
        FeatureKeys.HOME_NOTICES to (tr("হোমে নোটিস", "Notices on home") to tr("রঙিন নোটিস কার্ড।", "The coloured notice cards.")),
        FeatureKeys.HOME_CATEGORIES to (tr("হোমে বিভাগ", "Categories on home") to tr("বিভাগের ঘর।", "The grid of categories.")),
        FeatureKeys.HOME_FEATURED to (tr("বাছাই করা পণ্য", "Featured products") to tr("হোমে বাছাই করা পণ্যের সারি।", "The row of featured products on home.")),
        FeatureKeys.HOME_CONTACT to (tr("দ্রুত যোগাযোগ", "Quick contact") to tr("হোমে কল আর হোয়াটসঅ্যাপ বোতাম।", "Call and WhatsApp buttons on home.")),
        FeatureKeys.CATALOGUE_SEARCH to (tr("খোঁজা", "Search") to tr("পণ্য খোঁজার ঘর।", "The product search box.")),
        FeatureKeys.CATALOGUE_FILTERS to (tr("ফিল্টার", "Filters") to tr("পণ্যের তালিকা ছোট করে দেখা।", "Narrowing the product list.")),
        FeatureKeys.PRODUCT_ENQUIRY to (tr("পণ্যে জিজ্ঞাসা", "Ask about a product") to tr("পণ্যের পাতায় জিজ্ঞাসার বোতাম।", "The enquiry button on a product page.")),
        FeatureKeys.ENQUIRY to (tr("জিজ্ঞাসা ফর্ম", "Enquiry form") to tr("গ্রাহক বার্তা পাঠাতে পারেন।", "Customers can send you a message.")),
        FeatureKeys.CONTACT_CALL to (tr("কল বোতাম", "Call button") to tr("দোকানে ফোন করার বোতাম।", "Buttons that phone the shop.")),
        FeatureKeys.CONTACT_WHATSAPP to (tr("হোয়াটসঅ্যাপ বোতাম", "WhatsApp button") to tr("হোয়াটসঅ্যাপে বার্তার বোতাম।", "Buttons that open WhatsApp.")),
        FeatureKeys.STORE_INFO to (tr("দোকানের তথ্য", "Store info") to tr("ঠিকানা, সময় আর মানচিত্র।", "Address, hours and map.")),
        FeatureKeys.NOTICES_INBOX to (tr("নোটিস তালিকা", "Notices list") to tr("সব নোটিস এক জায়গায়।", "All notices in one place.")),
        FeatureKeys.SETTINGS_LANGUAGE to (tr("ভাষা বদল", "Language choice") to tr("গ্রাহক নিজে ভাষা বাছতে পারেন।", "Customers can pick their language.")),
        FeatureKeys.SETTINGS_THEME to (tr("আলো/অন্ধকার", "Light or dark") to tr("গ্রাহক অন্ধকার মোড বাছতে পারেন।", "Customers can pick dark mode.")),
        FeatureKeys.APP_UPDATE to (tr("আপডেটের বার্তা", "Update reminder") to tr("নতুন সংস্করণ এলে জানায়।", "Tells people when a new version is out.")),
        FeatureKeys.ANALYTICS to (tr("ব্যবহারের হিসাব", "Usage counts") to tr("কোন পাতা বেশি দেখা হয় তার হিসাব।", "Counts which screens are used most.")),
    )

    /** The Features screen rows: every listed switch, OFF when the server has no row for it. */
    fun switchesFor(flags: List<FeatureFlag>): List<FeatureSwitch> {
        val byKey = flags.associateBy { it.key }
        return SWITCHES.map { (key, words) -> FeatureSwitch(key, words.first, words.second, byKey[key]?.enabled ?: false) }
    }

    private fun tr(bn: String, en: String) = LocalizedText(bn, en)
}
