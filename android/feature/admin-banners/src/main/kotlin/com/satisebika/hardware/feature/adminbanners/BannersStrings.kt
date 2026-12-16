package com.satisebika.hardware.feature.adminbanners

import com.satisebika.hardware.core.localisation.tr

internal object BannersStrings {
    val title = tr("ব্যানার", "Banners")
    val subtitle = tr(
        "হোম পেজের উপরের ছবিগুলো। তীর দিয়ে ক্রম বদলান।",
        "The pictures at the top of the home page. Use the arrows to change the order.",
    )
    val add = tr("নতুন ব্যানার", "New banner")
    val empty = tr("এখনও কোনো ব্যানার নেই।", "No banners yet.")
    val noHeadline = tr("শিরোনাম নেই", "No headline")
    val moveUp = tr("উপরে সরান", "Move up")
    val moveDown = tr("নিচে সরান", "Move down")
    val switchOn = tr("চালু করুন", "Switch on")
    val switchOff = tr("বন্ধ করুন", "Switch off")
    val delete = tr("মুছে ফেলুন", "Delete")
    val deleteTitle = tr("ব্যানারটি মুছবেন?", "Delete this banner?")
    val deleteBody = tr("এটি আর ফেরত আনা যাবে না। শুধু লুকাতে চাইলে বন্ধ করুন।", "This can't be undone. Switch it off instead if you only want to hide it.")
    val newTitle = tr("নতুন ব্যানার", "New banner")
    val editTitle = tr("ব্যানার বদলান", "Edit banner")
    val picture = tr("ছবি", "Picture")
    val pictureHelp = tr("চওড়া ছবি ভালো দেখায় (যেমন ১৬:৯)।", "Wide pictures look best (for example 16:9).")
    val pickPicture = tr("ছবি বেছে নিন", "Choose a picture")
    val changePicture = tr("ছবি বদলান", "Change picture")
    val pictureMissing = tr("একটি ছবি বেছে নিন", "Choose a picture")
    val uploading = tr("ছবি আপলোড হচ্ছে…", "Uploading picture…")
    val headlineBn = tr("শিরোনাম (বাংলা)", "Headline (Bengali)")
    val headlineEn = tr("শিরোনাম (ইংরেজি)", "Headline (English)")
    val headlineHelp = tr("না লিখলে শুধু ছবি দেখাবে", "Leave empty to show only the picture")
    val opens = tr("ট্যাপ করলে খুলবে", "Opens when tapped")
    val linkNone = tr("কিছু না", "Nothing")
    val linkProduct = tr("পণ্য", "Product")
    val linkCategory = tr("ক্যাটাগরি", "Category")
    val pickProduct = tr("পণ্য বেছে নিন", "Choose a product")
    val pickCategory = tr("ক্যাটাগরি বেছে নিন", "Choose a category")
    val linkMissing = tr("কোনটি খুলবে তা বেছে নিন", "Choose what it opens")
    val linkGone = tr("এটি আর পাওয়া যাচ্ছে না", "This is no longer available")
    val targetsError = tr("পণ্য ও ক্যাটাগরির তালিকা আনা গেল না।", "Couldn't load the products and categories.")
    val noMatches = tr("কিছু পাওয়া যায়নি", "Nothing found")
    val activeSwitch = tr("চালু", "Switched on")
    val activeHelp = tr("বন্ধ থাকলে গ্রাহকরা এটি দেখতে পান না", "Customers don't see it while it's switched off")
    val saveBanner = tr("ব্যানার সেভ করুন", "Save banner")
    val savedDone = tr("ব্যানার সেভ হয়েছে", "Banner saved")
    val deletedDone = tr("ব্যানার মুছে ফেলা হয়েছে", "Banner deleted")
}
