package com.satisebika.hardware.feature.adminenquiries

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryPeriod
import com.satisebika.hardware.core.model.EnquiryStatus
import com.satisebika.hardware.core.model.LocalizedText

internal object EnquiriesStrings {
    val title = tr("জিজ্ঞাসা", "Enquiries")
    val subtitle = tr("গ্রাহকদের পাঠানো সব জিজ্ঞাসা", "Everything customers have asked")
    val searchHint = tr("নাম, ফোন, পণ্য বা বার্তা", "Name, phone, product or message")
    val allStatuses = tr("সব", "All")
    val empty = tr("এখানে কোনো জিজ্ঞাসা নেই।", "No enquiries here.")
    val emptyFiltered = tr("এই খোঁজে কিছু মেলেনি।", "Nothing matches this search.")
    val export = tr("CSV ডাউনলোড", "Download CSV")
    val exported = tr("CSV ফাইল সেভ হয়েছে", "CSV file saved")
    val exportFailed = tr("ফাইলটি সেভ করা গেল না", "Couldn't save the file")
    val product = tr("পণ্য", "Product")
    val quantity = tr("পরিমাণ", "Quantity")
    val message = tr("বার্তা", "Message")
    val callback = tr("কখন ফোন করবেন", "Best time to call")
    val language = tr("ভাষা", "Language")
    val received = tr("এসেছে", "Received")
    val status = tr("অবস্থা", "Status")
    val note = tr("ভেতরের নোট (গ্রাহক দেখতে পান না)", "Internal note (the customer never sees it)")
    val saveNote = tr("নোট সেভ করুন", "Save note")
    val noProduct = tr("সাধারণ জিজ্ঞাসা", "General enquiry")
    val close = tr("বন্ধ করুন", "Close")
    fun newCount(count: String) = tr("আজ ${count}টি নতুন", "$count new")
    val call = tr("ফোন", "Call")
    val whatsapp = tr("হোয়াটসঅ্যাপ", "WhatsApp")
    val whatsappAnswer = tr("হোয়াটসঅ্যাপে উত্তর", "Reply on WhatsApp")
    val markAnswered = tr("উত্তর দেওয়া হয়েছে", "Mark answered")
    val markClosed = tr("বন্ধ করুন", "Close it")
    val detailTitle = tr("জিজ্ঞাসার বিবরণ", "Enquiry")
    val customerMessage = tr("গ্রাহকের বার্তা", "Customer's message")
    val quickReplies = tr("দ্রুত উত্তর (হোয়াটসঅ্যাপে যাবে)", "Quick replies (opens WhatsApp)")
    fun itemsTitle(count: String) = tr("জিনিস ($count)", "Items ($count)")

    fun quickReplyLabel(reply: QuickReply): LocalizedText = when (reply) {
        QuickReply.PRICE -> tr("দাম জানাচ্ছি", "Sharing the price")
        QuickReply.IN_STOCK -> tr("স্টকে আছে", "In stock")
        QuickReply.VISIT -> tr("দোকানে আসুন", "Visit the shop")
        QuickReply.DELIVERY -> tr("ডেলিভারি সম্ভব", "We can deliver")
    }

    /** The quick reply's sentence, in the customer's language. */
    fun quickReplyText(reply: QuickReply, language: AppLanguage): String = when (reply) {
        QuickReply.PRICE -> tr("দাম জানাচ্ছি:", "Here is the price:")
        QuickReply.IN_STOCK -> tr("জিনিসটি এখন স্টকে আছে।", "It is in stock now.")
        QuickReply.VISIT -> tr("দোকানে চলে আসুন, আমরা তৈরি রাখব।", "Please come to the shop, we will keep it ready.")
        QuickReply.DELIVERY -> tr("আমরা বাড়িতে ডেলিভারি দিতে পারি।", "We can deliver it to your home.")
    }.get(language)

    fun count(shown: String) = tr("$shown টি জিজ্ঞাসা", "$shown enquiries")

    fun status(status: EnquiryStatus): LocalizedText = when (status) {
        EnquiryStatus.NEW -> tr("নতুন", "New")
        EnquiryStatus.CONTACTED -> tr("যোগাযোগ হয়েছে", "Contacted")
        EnquiryStatus.CLOSED -> tr("বন্ধ", "Closed")
    }

    fun period(period: EnquiryPeriod): LocalizedText = when (period) {
        EnquiryPeriod.TODAY -> tr("আজ", "Today")
        EnquiryPeriod.WEEK -> tr("৭ দিন", "7 days")
        EnquiryPeriod.MONTH -> tr("৩০ দিন", "30 days")
        EnquiryPeriod.ALL -> tr("সব সময়", "All time")
    }

    fun callback(time: CallbackTime): LocalizedText = when (time) {
        CallbackTime.ANY -> tr("যেকোনো সময়", "Any time")
        CallbackTime.MORNING -> tr("সকালে", "Morning")
        CallbackTime.AFTERNOON -> tr("দুপুরে", "Afternoon")
        CallbackTime.EVENING -> tr("সন্ধ্যায়", "Evening")
    }

    fun language(language: AppLanguage): LocalizedText = when (language) {
        AppLanguage.BN -> tr("বাংলা", "Bengali")
        AppLanguage.EN -> tr("ইংরেজি", "English")
    }

    /** The first line of a WhatsApp reply, in the language the customer wrote in. */
    fun whatsappReply(language: AppLanguage, name: String, product: String?): String {
        val who = name.trim().ifEmpty { null }
        val item = product?.trim()?.ifEmpty { null }
        return when (language) {
            AppLanguage.BN -> buildString {
                append("নমস্কার")
                who?.let { append(" ").append(it) }
                append(", সতীসেবিকা হার্ডওয়্যার থেকে লিখছি।")
                item?.let { append(" আপনার \"").append(it).append("\" জিজ্ঞাসার বিষয়ে।") }
            }
            AppLanguage.EN -> buildString {
                append("Hello")
                who?.let { append(" ").append(it) }
                append(", this is Satisebika Hardware.")
                item?.let { append(" About your enquiry for \"").append(it).append("\".") }
            }
        }
    }
}

/** Ready sentences the owner can send on WhatsApp in one tap. */
enum class QuickReply { PRICE, IN_STOCK, VISIT, DELIVERY }
