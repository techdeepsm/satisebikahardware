package com.satisebika.hardware.feature.enquiry

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.CallbackTime
import com.satisebika.hardware.core.model.EnquiryField
import com.satisebika.hardware.core.model.EnquiryProblem
import com.satisebika.hardware.core.model.LocalizedText

internal object EnquiryStrings {
    val tab = tr("তালিকা", "My list")
    val listTitle = tr("আমার তালিকা", "My list")
    val listIntro = tr(
        "যা যা লাগবে তালিকায় রাখুন, তারপর একবারে দোকানে পাঠান। দোকান দাম জানিয়ে ফোন করবে।",
        "Put what you need on the list, then send it to the shop in one go. The shop will call you with prices.",
    )
    val items = tr("টি জিনিস", " items")
    val emptyTitle = tr("তালিকা এখনও খালি", "Your list is empty")
    val emptyBody = tr(
        "পণ্যের পাশে \"তালিকায় যোগ\" চাপুন, অথবা নিচে লিখে দিন কী দরকার।",
        "Tap \"Add to list\" on any product, or write below what you need.",
    )
    val browse = tr("পণ্য দেখুন", "Browse products")
    val more = tr("আরও যোগ করুন", "Add more")
    val increase = tr("আরও একটি", "One more")
    val decrease = tr("একটি কম", "One less")
    val remove = tr("তালিকা থেকে বাদ দিন", "Remove from list")
    val formTitle = tr("আপনার তথ্য", "Your details")
    val note = tr("আর কিছু জানাতে চান? (সাইজ, ব্র্যান্ড, কবে লাগবে)", "Anything else? (size, brand, when you need it)")
    val sendList = tr("জিজ্ঞাসা পাঠান", "Send enquiry")
    val sendWhatsapp = tr("হোয়াটসঅ্যাপে পাঠান", "Send on WhatsApp")
    val title = tr("দোকানে জিজ্ঞাসা পাঠান", "Send an enquiry to the shop")
    val intro = tr(
        "আপনার নাম ও ফোন নম্বর দিন। দোকান থেকে আপনাকে ফোন করা হবে।",
        "Leave your name and phone number, and the shop will call you back.",
    )
    val name = tr("আপনার নাম", "Your name")
    val phone = tr("মোবাইল নম্বর", "Mobile number")
    val product = tr("কোন জিনিস", "Product")
    val quantity = tr("কতটা লাগবে (যেমন ৫০ বস্তা)", "How much (e.g. 50 bags)")
    val message = tr("আর কিছু জানাতে চান?", "Anything else to tell the shop?")
    val messageRequired = tr("কী দরকার লিখুন", "What do you need?")
    val callbackTitle = tr("কখন ফোন করলে সুবিধা?", "When should the shop call?")
    val send = tr("পাঠান", "Send")
    val sending = tr("পাঠানো হচ্ছে…", "Sending…")

    val sentTitle = tr("আপনার জিজ্ঞাসা দোকানে পৌঁছেছে", "Your enquiry reached the shop")
    val sentBody = tr("দোকান খোলা থাকলে শীঘ্রই আপনাকে ফোন করা হবে।", "The shop will call you soon during opening hours.")
    val queuedTitle = tr("জিজ্ঞাসা ফোনে রাখা হয়েছে", "Your enquiry is saved on this phone")
    val queuedBody = tr(
        "এখন ইন্টারনেট নেই। ইন্টারনেট এলে নিজে থেকেই দোকানে পাঠানো হবে, অ্যাপ বন্ধ থাকলেও।",
        "There's no internet right now. It will go to the shop by itself once you're online, even if the app is closed.",
    )
    val done = tr("ঠিক আছে", "Done")
    val keepBrowsing = tr("আরও পণ্য দেখুন", "Keep browsing")
    val waiting = tr("টি জিজ্ঞাসা ইন্টারনেটের অপেক্ষায়", " enquiries waiting for internet")

    fun callback(time: CallbackTime): LocalizedText = when (time) {
        CallbackTime.ANY -> tr("যেকোনো সময়", "Any time")
        CallbackTime.MORNING -> tr("সকালে", "Morning")
        CallbackTime.AFTERNOON -> tr("দুপুরে", "Afternoon")
        CallbackTime.EVENING -> tr("সন্ধ্যায়", "Evening")
    }

    fun problem(field: EnquiryField, problem: EnquiryProblem): LocalizedText = when (problem) {
        EnquiryProblem.REQUIRED -> when (field) {
            EnquiryField.NAME -> tr("নাম লিখুন", "Please enter your name")
            EnquiryField.PHONE -> tr("মোবাইল নম্বর লিখুন", "Please enter your mobile number")
            else -> tr("কী দরকার একটু লিখুন", "Please say what you need")
        }
        EnquiryProblem.TOO_SHORT -> tr("আরেকটু বড় করে লিখুন", "That's too short")
        EnquiryProblem.TOO_LONG -> tr("একটু ছোট করে লিখুন", "That's too long")
        EnquiryProblem.INVALID_PHONE -> tr("১০ সংখ্যার মোবাইল নম্বর দিন", "Enter a 10-digit mobile number")
    }
}
