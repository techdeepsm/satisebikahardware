package com.satisebika.hardware.feature.adminnotices

import com.satisebika.hardware.core.localisation.tr

internal object NoticesStrings {
    val title = tr("নোটিশ", "Notices")
    val subtitle = tr(
        "হোম পেজে দেখানো ছোট বার্তা, যেমন ছুটি বা নতুন মাল আসার খবর।",
        "Short messages on the home page, such as a holiday or new stock arriving.",
    )
    val add = tr("নতুন নোটিশ", "New notice")
    val empty = tr("এখনও কোনো নোটিশ নেই।", "No notices yet.")
    val switchOn = tr("চালু করুন", "Switch on")
    val switchOff = tr("বন্ধ করুন", "Switch off")
    val delete = tr("মুছে ফেলুন", "Delete")
    val deleteTitle = tr("নোটিশটি মুছবেন?", "Delete this notice?")
    val deleteBody = tr("এটি আর ফেরত আনা যাবে না। শুধু লুকাতে চাইলে বন্ধ করুন।", "This can't be undone. Switch it off instead if you only want to hide it.")
    val newTitle = tr("নতুন নোটিশ", "New notice")
    val editTitle = tr("নোটিশ বদলান", "Edit notice")
    val textBn = tr("বার্তা (বাংলা)", "Message (Bengali)")
    val textEn = tr("বার্তা (ইংরেজি)", "Message (English)")
    val textMissing = tr("অন্তত একটি ভাষায় বার্তা লিখুন", "Write the message in at least one language")
    val style = tr("ধরন", "Style")
    val preview = tr("গ্রাহকরা এভাবে দেখবেন", "How customers will see it")
    val activeSwitch = tr("চালু", "Switched on")
    val activeHelp = tr("বন্ধ থাকলে গ্রাহকরা এটি দেখতে পান না", "Customers don't see it while it's switched off")
    val saveNotice = tr("নোটিশ সেভ করুন", "Save notice")
    val savedDone = tr("নোটিশ সেভ হয়েছে", "Notice saved")
    val deletedDone = tr("নোটিশ মুছে ফেলা হয়েছে", "Notice deleted")
}
