package com.satisebika.hardware.feature.admin

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SignInError

internal object AdminStrings {
    val signInTitle = tr("অ্যাডমিন লগইন", "Admin sign-in")
    val signInBody = tr("শুধু দোকানের মালিক ও কর্মীদের জন্য।", "For the shop's owner and staff only.")
    val email = tr("ইমেল", "Email")
    val password = tr("পাসওয়ার্ড", "Password")
    val showPassword = tr("পাসওয়ার্ড দেখান", "Show password")
    val hidePassword = tr("পাসওয়ার্ড লুকান", "Hide password")
    val signIn = tr("লগইন করুন", "Sign in")
    val signingIn = tr("লগইন হচ্ছে…", "Signing in…")
    val backToShop = tr("দোকানে ফিরে যান", "Back to the shop")

    val adminHome = tr("অ্যাডমিন", "Admin")
    val signedInAs = tr("লগইন করেছেন", "Signed in as")
    val role = tr("ভূমিকা", "Role")
    val tools = tr("আপনার টুল", "Your tools")
    val noToolsTitle = tr("এখনও কোনো টুল চালু নেই", "No tools are switched on yet")
    val noToolsBody = tr(
        "আপনার ভূমিকার জন্য অ্যাডমিন টুল চালু হলে এখানে দেখা যাবে।",
        "Admin tools for your role will appear here once they're switched on.",
    )
    val signOut = tr("লগআউট", "Sign out")

    val dashboard = tr("আজকের হিসাব", "At a glance")
    val enquiriesToday = tr("আজকের জিজ্ঞাসা", "Enquiries today")
    val enquiriesWeek = tr("গত ৭ দিনে", "Last 7 days")
    val enquiriesNew = tr("নতুন, উত্তর বাকি", "New, not yet answered")
    val enquiriesContacted = tr("যোগাযোগ করা হয়েছে", "Contacted")
    val enquiriesClosedWeek = tr("এই সপ্তাহে বন্ধ", "Closed this week")
    val productsActive = tr("চালু পণ্য", "Products on sale")
    val productsLow = tr("স্টক কম", "Low stock")
    val productsOut = tr("স্টক নেই", "Out of stock")
    val topEnquired = tr("সবচেয়ে বেশি জিজ্ঞাসা (৩০ দিন)", "Most asked about (30 days)")
    val noEnquiriesYet = tr("এখনও কোনো জিজ্ঞাসা আসেনি।", "No enquiries yet.")
    val openInbox = tr("জিজ্ঞাসা দেখুন", "Open enquiries")
    fun timesAsked(count: String) = tr("$count বার", "$count times")
    val checking = tr("যাচাই হচ্ছে…", "Checking…")

    val noPermissionTitle = tr("অনুমতি নেই", "No permission")
    val noPermissionBody = tr(
        "এই পাতাটি খোলার অনুমতি আপনার ভূমিকায় নেই। দরকার হলে মালিককে জিজ্ঞেস করুন।",
        "Your role doesn't allow this page. Ask the owner if you need it.",
    )
    val toAdminHome = tr("অ্যাডমিন হোমে যান", "Go to admin home")

    fun error(error: SignInError): LocalizedText = when (error) {
        SignInError.WRONG_DETAILS -> tr("ইমেল বা পাসওয়ার্ড ঠিক নয়।", "The email or password is wrong.")
        SignInError.EMAIL_NOT_CONFIRMED -> tr(
            "এই অ্যাকাউন্টের ইমেল এখনও নিশ্চিত করা হয়নি।",
            "This account's email hasn't been confirmed yet.",
        )
        SignInError.NOT_ADMIN -> tr("এই অ্যাকাউন্টে অ্যাডমিন অনুমতি নেই।", "This account doesn't have admin access.")
        SignInError.TOO_MANY_TRIES -> tr(
            "অনেকবার চেষ্টা হয়েছে। কয়েক মিনিট পরে আবার চেষ্টা করুন।",
            "Too many tries. Please wait a few minutes and try again.",
        )
        SignInError.OFFLINE -> tr(
            "ইন্টারনেট সংযোগ নেই। সংযোগ পেলে আবার চেষ্টা করুন।",
            "No internet connection. Try again when you're online.",
        )
        SignInError.SERVER -> tr(
            "সার্ভারে সমস্যা হয়েছে। একটু পরে আবার চেষ্টা করুন।",
            "The server had a problem. Please try again shortly.",
        )
        SignInError.NOT_CONFIGURED -> tr(
            "এই অ্যাপটি দোকানের সার্ভারের সঙ্গে যুক্ত নয়।",
            "This copy of the app isn't connected to the shop's server.",
        )
    }
}
