package com.satisebika.hardware.feature.adminproducts

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.ProductProblem
import com.satisebika.hardware.core.model.StockStatus

internal object ProductsStrings {
    val title = tr("পণ্য", "Products")
    val stockTitle = tr("স্টক", "Stock")
    val stockSubtitle = tr("কয়েকটি পণ্য বেছে একসাথে স্টক বদলান", "Pick products and change their stock together")
    val searchHint = tr("নাম, ব্র্যান্ড বা ক্যাটাগরি", "Name, brand or category")
    val active = tr("চালু", "Active")
    val archived = tr("আর্কাইভ", "Archived")
    val add = tr("নতুন পণ্য", "New product")
    val empty = tr("এখনও কোনো পণ্য নেই।", "No products yet.")
    val emptyArchived = tr("কোনো পণ্য আর্কাইভ করা নেই।", "No archived products.")
    val emptyFiltered = tr("এই খোঁজে কিছু মেলেনি।", "Nothing matches this search.")
    val more = tr("আরও", "More")
    val edit = tr("বদলান", "Edit")
    val duplicate = tr("কপি করুন", "Duplicate")
    val archive = tr("আর্কাইভ করুন", "Archive")
    val restore = tr("আবার চালু করুন", "Restore")
    val archivedDone = tr("পণ্যটি আর্কাইভ হয়েছে, গ্রাহকরা আর দেখতে পাবেন না", "Archived. Customers no longer see it")
    val restoredDone = tr("পণ্যটি আবার চালু হয়েছে", "Restored. Customers can see it again")
    val featured = tr("বিশেষ", "Featured")
    val priceHidden = tr("লুকানো", "hidden")
    val noCategory = tr("ক্যাটাগরি নেই", "No category")
    fun titleCount(n: String) = tr("পণ্য ($n)", "Products ($n)")
    fun heroLine(inStock: String, low: String) = tr("${inStock}টি স্টকে · ${low}টি কম", "$inStock in stock · $low running low")
    fun stockLine(stock: StockStatus): LocalizedText = when (stock) {
        StockStatus.IN_STOCK -> tr("স্টকে আছে", "In stock")
        StockStatus.LOW -> tr("স্টক কম", "Running low")
        StockStatus.OUT_OF_STOCK -> tr("স্টক নেই", "Out of stock")
    }
    fun count(n: String) = tr("$n টি পণ্য", "$n products")

    // Editor
    val newTitle = tr("নতুন পণ্য", "New product")
    val editTitle = tr("পণ্য বদলান", "Edit product")
    val copyTitle = tr("পণ্যের কপি", "Copy of product")
    val copyNote = tr("এটি একটি কপি। সেভ করলে নতুন পণ্য হবে।", "This is a copy. Saving makes a new product.")
    val sectionName = tr("নাম ও বিবরণ", "Name and description")
    val sectionPhotos = tr("ছবি", "Photos")
    val sectionDetails = tr("বিস্তারিত", "Details")
    val sectionPrice = tr("দাম", "Price")
    val sectionShow = tr("দেখানো", "Display")
    val nameBn = tr("নাম (বাংলা)", "Name (Bengali)")
    val nameEn = tr("নাম (ইংরেজি)", "Name (English)")
    val descriptionBn = tr("বিবরণ (বাংলা)", "Description (Bengali)")
    val descriptionEn = tr("বিবরণ (ইংরেজি)", "Description (English)")
    val category = tr("ক্যাটাগরি", "Category")
    val pickCategory = tr("ক্যাটাগরি বেছে নিন", "Choose a category")
    val hiddenCategory = tr("(লুকানো)", "(hidden)")
    val brand = tr("ব্র্যান্ড", "Brand")
    val unitBn = tr("একক (বাংলা), যেমন: পিস, কেজি", "Unit (Bengali), e.g. পিস, কেজি")
    val unitEn = tr("একক (ইংরেজি), যেমন: piece, kg", "Unit (English), e.g. piece, kg")
    val price = tr("দাম (₹)", "Price (₹)")
    val priceHelp = tr("খালি রাখলে \"দাম জানতে যোগাযোগ করুন\" দেখাবে", "Leave blank to show \"Contact for price\"")
    val showPrice = tr("গ্রাহকদের দাম দেখান", "Show the price to customers")
    val showPriceHelp = tr("বন্ধ থাকলে \"দাম জানতে যোগাযোগ করুন\" দেখাবে", "When off, customers see \"Contact for price\"")
    val stock = tr("স্টক", "Stock")
    val featuredSwitch = tr("হোমে বিশেষ পণ্য হিসেবে দেখান", "Show as featured on the home screen")
    val order = tr("ক্রম (ছোট সংখ্যা আগে দেখায়)", "Order (smaller numbers show first)")
    val addPhotos = tr("ছবি যোগ করুন", "Add photos")
    val photosHelp = tr("সর্বোচ্চ ৬টি। প্রথম ছবিটিই মূল ছবি।", "Up to 6. The first photo is the main one.")
    val uploading = tr("ছবি আপলোড হচ্ছে…", "Uploading photos…")
    val removePhoto = tr("ছবি সরান", "Remove photo")
    val moveFirst = tr("মূল ছবি করুন", "Make main photo")
    val tooManyPicked = tr("৬টির বেশি ছবি রাখা যায় না, বাকিগুলো বাদ গেছে", "Only 6 photos fit; the rest were left out")
    val saveProduct = tr("পণ্য সেভ করুন", "Save product")
    val waitUploads = tr("ছবি আপলোড শেষ হওয়া পর্যন্ত অপেক্ষা করুন", "Wait for the photos to finish uploading")
    val fixProblems = tr("লাল চিহ্ন দেওয়া ঘরগুলো ঠিক করুন", "Please fix the fields marked in red")
    val savedDone = tr("পণ্য সেভ হয়েছে", "Product saved")
    val archivedBanner = tr("এই পণ্যটি আর্কাইভ করা, গ্রাহকরা দেখতে পান না।", "This product is archived, so customers can't see it.")

    // Stock
    val allStock = tr("সব", "All")
    val selectAll = tr("সব বাছুন", "Select all")
    val clearSelection = tr("বাছাই মুছুন", "Clear")
    fun selected(n: String) = tr("$n টি বাছা হয়েছে", "$n selected")
    val setTo = tr("স্টক বদলে করুন:", "Set stock to:")
    fun stockDone(n: String) = tr("$n টি পণ্যের স্টক বদলেছে", "Stock changed for $n products")
    val pickFirst = tr("স্টক বদলাতে পণ্যে ট্যাপ করে বাছুন", "Tap products to pick them, then set their stock")

    fun stock(stock: StockStatus): LocalizedText = when (stock) {
        StockStatus.IN_STOCK -> tr("আছে", "In stock")
        StockStatus.LOW -> tr("কম আছে", "Low")
        StockStatus.OUT_OF_STOCK -> tr("নেই", "Out")
    }

    fun problem(problem: ProductProblem): LocalizedText = when (problem) {
        ProductProblem.NAME_MISSING -> tr("অন্তত একটি ভাষায় নাম লিখুন", "Enter a name in at least one language")
        ProductProblem.CATEGORY_MISSING -> tr("একটি ক্যাটাগরি বেছে নিন", "Choose a category")
        ProductProblem.PRICE_INVALID -> tr("দামটি সংখ্যায় লিখুন, যেমন 420 বা 420.50", "Enter the price as a number, like 420 or 420.50")
        ProductProblem.ORDER_INVALID -> tr("০ থেকে ৯৯৯৯৯ এর মধ্যে একটি সংখ্যা লিখুন", "Enter a whole number from 0 to 99999")
        ProductProblem.TOO_MANY_PHOTOS -> tr("সর্বোচ্চ ৬টি ছবি রাখা যায়", "Keep at most 6 photos")
    }
}
