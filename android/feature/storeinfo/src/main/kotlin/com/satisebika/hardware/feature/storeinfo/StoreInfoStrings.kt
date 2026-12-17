package com.satisebika.hardware.feature.storeinfo

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.LocalizedText
import java.time.DayOfWeek

internal object StoreInfoStrings {
    val tab = tr("দোকান", "Shop")
    val open = tr("এখন খোলা", "Open now")
    val closed = tr("এখন বন্ধ", "Closed now")
    val closedToday = tr("আজ দোকান বন্ধ", "Closed today")
    val holiday = tr("আজ ছুটি", "Holiday today")
    val closesAt = tr("বন্ধ হবে", "Closes at")
    val opensAt = tr("খুলবে", "Opens at")
    val contact = tr("যোগাযোগ", "Contact")
    val address = tr("ঠিকানা", "Address")
    val showOnMap = tr("ম্যাপে দেখুন", "Show on map")
    val directions = tr("রাস্তা", "Directions")
    val hours = tr("দোকান খোলার সময়", "Opening hours")
    val dayClosed = tr("বন্ধ", "Closed")
    val today = tr("আজ", "Today")
    val quickContactTitle = tr("দোকানে যোগাযোগ করুন", "Contact the shop")
    val quickContactBody = tr("দাম, স্টক বা ডেলিভারি জানতে ফোন বা মেসেজ করুন।", "Call or message for prices, stock or delivery.")

    fun day(day: DayOfWeek): LocalizedText = when (day) {
        DayOfWeek.MONDAY -> tr("সোমবার", "Monday")
        DayOfWeek.TUESDAY -> tr("মঙ্গলবার", "Tuesday")
        DayOfWeek.WEDNESDAY -> tr("বুধবার", "Wednesday")
        DayOfWeek.THURSDAY -> tr("বৃহস্পতিবার", "Thursday")
        DayOfWeek.FRIDAY -> tr("শুক্রবার", "Friday")
        DayOfWeek.SATURDAY -> tr("শনিবার", "Saturday")
        DayOfWeek.SUNDAY -> tr("রবিবার", "Sunday")
    }
}
