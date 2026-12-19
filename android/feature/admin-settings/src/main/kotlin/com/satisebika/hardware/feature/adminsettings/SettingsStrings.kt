package com.satisebika.hardware.feature.adminsettings

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.StoreTheme
import java.time.DayOfWeek

internal object SettingsStrings {
    val title = tr("দোকানের সেটিংস", "Store settings")
    val subtitle = tr("নাম, সময়, ছুটি, লোগো আর রং। সব ফোনে কয়েক সেকেন্ডে দেখা যায়।", "Name, hours, holidays, logo and colours. Every phone shows changes within seconds.")

    val closedToday = tr("আজ দোকান বন্ধ", "Closed today")
    val closedTodayHelp = tr("শুধু আজকের জন্য। কাল নিজে থেকেই খোলা দেখাবে।", "For today only. Tomorrow the normal hours come back on their own.")
    val closedTodayOn = tr("আজ বন্ধ দেখানো হচ্ছে", "Showing closed for today")
    val closedTodayOff = tr("আজ সাধারণ সময় দেখানো হচ্ছে", "Showing normal hours for today")

    val details = tr("দোকানের তথ্য", "Shop details")
    val nameBn = tr("দোকানের নাম (বাংলা)", "Shop name (Bengali)")
    val nameEn = tr("দোকানের নাম (ইংরেজি)", "Shop name (English)")
    val nameMissing = tr("অন্তত একটি ভাষায় নাম লিখুন", "Write the name in at least one language")
    val taglineBn = tr("ছোট পরিচিতি (বাংলা)", "Tagline (Bengali)")
    val taglineEn = tr("ছোট পরিচিতি (ইংরেজি)", "Tagline (English)")
    val addressBn = tr("ঠিকানা (বাংলা)", "Address (Bengali)")
    val addressEn = tr("ঠিকানা (ইংরেজি)", "Address (English)")
    val phone = tr("ফোন নম্বর", "Phone number")
    val whatsapp = tr("হোয়াটসঅ্যাপ নম্বর", "WhatsApp number")
    val phoneHelp = tr("১০ অঙ্কের মোবাইল নম্বর", "10-digit mobile number")
    val phoneInvalid = tr("১০ অঙ্কের সঠিক মোবাইল নম্বর লিখুন", "Enter a valid 10-digit mobile number")

    val logo = tr("লোগো", "Logo")
    val logoHelp = tr("চৌকো ছবি সবচেয়ে ভালো দেখায়।", "A square picture looks best.")
    val pickLogo = tr("লোগো বাছুন", "Choose logo")
    val changeLogo = tr("লোগো বদলান", "Change logo")
    val removeLogo = tr("লোগো সরান", "Remove logo")
    val uploading = tr("আপলোড হচ্ছে…", "Uploading…")

    val hours = tr("সাপ্তাহিক সময়", "Weekly hours")
    val hoursHelp = tr("দুপুরে বিরতি থাকলে দুটি সময় দিন।", "Add two shifts for a lunch break.")
    val hoursInvalid = tr("লাল দিনগুলোতে সময় ঠিক করুন: শেষ সময় শুরুর পরে হতে হবে, আর সময় একটার ওপর আরেকটা পড়বে না।", "Fix the days in red: each shift must end after it starts, and shifts must not overlap.")
    val closed = tr("বন্ধ", "Closed")
    val open = tr("খোলা", "Open")
    val addShift = tr("সময় যোগ করুন", "Add shift")
    val removeShift = tr("সময় সরান", "Remove shift")
    val copyToAll = tr("সব দিনে একই সময়", "Same hours every day")
    val opens = tr("খোলে", "Opens")
    val closes = tr("বন্ধ হয়", "Closes")

    val holidays = tr("ছুটির দিন", "Holidays")
    val holidaysHelp = tr("এই দিনগুলোতে দোকান বন্ধ দেখাবে। পুরনো দিন সেভ করলে সরে যায়।", "The shop shows closed on these days. Past days are removed when you save.")
    val noHolidays = tr("কোনো ছুটি দেওয়া নেই", "No holidays added")
    val addHoliday = tr("ছুটি যোগ করুন", "Add holiday")
    val removeHoliday = tr("ছুটি সরান", "Remove holiday")

    val language = tr("শুরুর ভাষা", "Starting language")
    val languageHelp = tr("যারা নিজে ভাষা বাছেননি তাঁরা এই ভাষায় অ্যাপ দেখবেন।", "People who haven't picked a language see the app in this one.")
    val bengali = tr("বাংলা", "Bengali")
    val english = tr("ইংরেজি", "English")

    val colours = tr("রং", "Colours")
    val coloursHelp = tr("উপরের বার, বোতাম আর শিরোনামের রং। হলুদ বোতাম সব জায়গায় থাকে।", "The colour of top bars, buttons and headings. Yellow buttons stay the same.")

    val save = tr("সেটিংস সেভ করুন", "Save settings")
    val savedDone = tr("সেটিংস সেভ হয়েছে", "Settings saved")
    val unsaved = tr("সেভ না করা বদল আছে", "You have unsaved changes")
    val discard = tr("বদল বাতিল", "Undo changes")
    val ok = tr("ঠিক আছে", "OK")

    fun themeName(theme: StoreTheme): LocalizedText = when (theme) {
        StoreTheme.CLASSIC -> tr("নেভি", "Navy")
        StoreTheme.FOREST -> tr("সবুজ", "Green")
        StoreTheme.MAROON -> tr("মেরুন", "Maroon")
        StoreTheme.OCEAN -> tr("নীল", "Blue")
    }

    fun languageName(language: AppLanguage): LocalizedText = if (language == AppLanguage.BN) bengali else english

    fun dayName(day: DayOfWeek): LocalizedText = when (day) {
        DayOfWeek.MONDAY -> tr("সোমবার", "Monday")
        DayOfWeek.TUESDAY -> tr("মঙ্গলবার", "Tuesday")
        DayOfWeek.WEDNESDAY -> tr("বুধবার", "Wednesday")
        DayOfWeek.THURSDAY -> tr("বৃহস্পতিবার", "Thursday")
        DayOfWeek.FRIDAY -> tr("শুক্রবার", "Friday")
        DayOfWeek.SATURDAY -> tr("শনিবার", "Saturday")
        DayOfWeek.SUNDAY -> tr("রবিবার", "Sunday")
    }
}

internal object FeaturesStrings {
    val title = tr("ফিচার", "Features")
    val subtitle = tr("অ্যাপের কোন অংশ গ্রাহকরা দেখবেন তা চালু বা বন্ধ করুন। বদল কয়েক সেকেন্ডে সব ফোনে যায়।", "Switch parts of the app on or off for customers. Changes reach every phone within seconds.")
    val switchedOn = tr("চালু হয়েছে", "Switched on")
    val switchedOff = tr("বন্ধ হয়েছে", "Switched off")
}
