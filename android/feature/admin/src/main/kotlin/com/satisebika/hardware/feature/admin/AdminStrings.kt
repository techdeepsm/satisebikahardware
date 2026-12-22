package com.satisebika.hardware.feature.admin

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.CreateLoginResult
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.SignInError

internal object AdminStrings {
    val signInTitle = tr("অ্যাডমিন লগইন", "Admin sign-in")
    val signInBody = tr("শুধু দোকানের মালিক ও কর্মীদের জন্য।", "For the shop's owner and staff only.")
    val email = tr("মোবাইল নম্বর বা ইউজারনেম", "Mobile number or username")
    val joinCode = tr("যোগদান কোড (৬ সংখ্যা)", "Join code (6 digits)")
    val joinCodeHelp = tr("মালিক কর্মী তালিকায় এই কোডটি দেখতে পাবেন।", "The owner sees this code under Staff.")
    val password = tr("পাসওয়ার্ড", "Password")
    val showPassword = tr("পাসওয়ার্ড দেখান", "Show password")
    val hidePassword = tr("পাসওয়ার্ড লুকান", "Hide password")
    val signIn = tr("লগইন করুন", "Sign in")
    val signingIn = tr("লগইন হচ্ছে…", "Signing in…")

    val newStaffLink = tr("নতুন কর্মী? নিজের লগইন তৈরি করুন", "New staff? Make your login")
    val createTitle = tr("কর্মীর লগইন তৈরি", "Make a staff login")
    val createBody = tr(
        "প্রথমে মালিক আপনার মোবাইল নম্বর বা ইউজারনেম কর্মী তালিকায় যোগ করবেন এবং একটি ৬ সংখ্যার কোড দেবেন। সেটি দিয়ে এখানে নিজের পাসওয়ার্ড ঠিক করুন।",
        "First the owner adds your mobile number or username under Staff and gives you a 6-digit code. Use it here to set your own password.",
    )
    val newPassword = tr("নতুন পাসওয়ার্ড", "New password")
    val repeatPassword = tr("পাসওয়ার্ড আবার লিখুন", "Type the password again")
    val passwordRule = tr("অন্তত ৮টি অক্ষর", "At least 8 characters")
    val passwordsDiffer = tr("দুটি পাসওয়ার্ড মিলছে না।", "The two passwords don't match.")
    val createButton = tr("লগইন তৈরি করুন", "Make login")
    val creating = tr("তৈরি হচ্ছে…", "Making it…")
    val toSignIn = tr("লগইন পাতায় ফিরুন", "Back to sign-in")
    val createReady = tr("লগইন তৈরি হয়েছে।", "Your login is ready.")
    val createNextStep = tr(
        "এখন লগইন পাতায় ফিরে মোবাইল নম্বর বা ইউজারনেম আর নতুন পাসওয়ার্ড দিয়ে লগইন করুন।",
        "Go back and sign in with your mobile number or username and your new password.",
    )
    fun createError(result: CreateLoginResult): LocalizedText = when (result) {
        CreateLoginResult.ALREADY_EXISTS -> tr(
            "এই নম্বর বা ইউজারনেমে আগে থেকেই লগইন আছে। লগইন পাতায় গিয়ে লগইন করুন।",
            "This mobile number or username already has a login. Go back and sign in.",
        )
        CreateLoginResult.NOT_INVITED -> tr(
            "এই নম্বর বা ইউজারনেম কর্মী তালিকায় নেই। মালিককে যোগ করতে বলুন।",
            "This mobile number or username isn't on the staff list yet. Ask the owner to add it.",
        )
        CreateLoginResult.WRONG_CODE -> tr("কোডটি মিলছে না। মালিকের কাছে কোডটি আবার দেখে নিন।", "That code doesn't match. Check the code with the owner.")
        CreateLoginResult.CODE_LOCKED -> tr(
            "অনেকবার ভুল কোড দেওয়া হয়েছে। মালিককে আপনাকে আবার যোগ করতে বলুন, নতুন কোড পাবেন।",
            "Too many wrong codes. Ask the owner to add you again for a new code.",
        )
        CreateLoginResult.WEAK_PASSWORD -> tr("আরও লম্বা বা কঠিন পাসওয়ার্ড দিন।", "Please choose a longer or harder password.")
        CreateLoginResult.TOO_MANY_TRIES -> tr(
            "অনেকবার চেষ্টা হয়েছে। কিছুক্ষণ পরে আবার চেষ্টা করুন।",
            "Too many tries. Please try again a little later.",
        )
        CreateLoginResult.OFFLINE -> error(SignInError.OFFLINE)
        CreateLoginResult.NOT_CONFIGURED -> error(SignInError.NOT_CONFIGURED)
        CreateLoginResult.SERVER, CreateLoginResult.READY -> error(SignInError.SERVER)
    }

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

    val appName = tr("সতীসেবিকা অ্যাডমিন", "Satisebika Admin")
    val greeting = tr("নমস্কার, আজকের অবস্থা", "Hello, here's today")
    val greetingPlain = tr("নমস্কার", "Hello")
    fun newHeadline(count: String, zero: Boolean) =
        if (zero) tr("নতুন কোনো জিজ্ঞাসা নেই", "No new enquiries") else tr("${count}টি নতুন জিজ্ঞাসা এসেছে", "$count new enquiries")
    val statNew = tr("নতুন", "New")
    val statWaiting = tr("উত্তর বাকি", "To answer")
    val statProducts = tr("পণ্য", "Products")
    val statLow = tr("স্টক কম", "Low stock")
    fun waitingAlert(count: String) = tr(
        "${count}টি জিজ্ঞাসার ৩ ঘণ্টা ধরে উত্তর বাকি",
        "$count enquiries have waited over 3 hours",
    )
    val see = tr("দেখুন", "See")
    val todaySales = tr("আজকের বিক্রি", "Today's sales")
    fun billsToday(count: String) = tr("${count}টি বিল", "$count bills")
    fun profitToday(amount: String) = tr("লাভ $amount", "Profit $amount")
    val insightBest = tr("আজ সবচেয়ে বেশি বিক্রি", "Best seller today")
    fun insightBestLine(qty: String, unit: String, amount: String) = tr("$qty $unit · $amount", "$qty $unit · $amount")
    val insightWeek = tr("গত সপ্তাহের এই দিনের তুলনায়", "Against this day last week")
    fun insightUp(percent: String) = tr("$percent% বেশি", "$percent% more")
    fun insightDown(percent: String) = tr("$percent% কম", "$percent% less")
    val insightSame = tr("একই রকম", "About the same")
    fun insightLastWeek(amount: String) = tr("গত সপ্তাহে $amount", "Last week $amount")
    val insightNoLastWeek = tr("গত সপ্তাহের এই দিনে বিক্রি ছিল না", "No sales on this day last week")
    val insightSlow = tr("৬০ দিনে বিক্রি হয়নি", "Not sold in 60 days")
    fun insightSlowLine(count: String, amount: String) = tr("${count}টি পণ্য · মাল আটকে $amount", "$count items · $amount of stock")
    val openReports = tr("রিপোর্ট", "Reports")
    val newBill = tr("নতুন বিল", "New bill")
    val answer = tr("উত্তর দিন", "Answer")
    val weekTitle = tr("জিজ্ঞাসা, এই সপ্তাহ", "Enquiries this week")
    fun weekTotal(count: String) = tr("মোট $count", "Total $count")
    val quickActions = tr("দ্রুত কাজ", "Quick actions")
    val lowStockTitle = tr("স্টক কম", "Running low")
    val updateStock = tr("স্টক আপডেট", "Update stock")
    val outOfStockPill = tr("স্টক নেই", "Out")
    val lowPill = tr("কম", "Low")
    val allGood = tr("সব পণ্যের স্টক ঠিক আছে।", "Every product has enough stock.")

    val moreTitle = tr("আরও", "More")

    val demoTitle = tr("ডেমো লগইন", "Demo login")
    val demoBody = tr(
        "এখানে সব কিছু নমুনা তথ্য। যা বদলাবেন তা আসল দোকান বা গ্রাহকের অ্যাপে দেখা যাবে না।",
        "Everything here is sample data. Nothing you change shows in the real shop or the customer app.",
    )
    val demoReset = tr("ডেমোর তথ্য নতুন করে সাজান", "Reset demo data")
    val demoResetWorking = tr("নতুন করে সাজানো হচ্ছে…", "Resetting…")
    val demoResetDone = tr("ডেমো আবার নতুনের মতো, এক মাসের নমুনা বিক্রি সহ।", "The demo is fresh again, with a month of sample sales.")
    val demoResetFailed = tr("এখন করা গেল না। আবার চেষ্টা করুন।", "That didn't work just now. Please try again.")
    val demoResetQuestion = tr("ডেমোর তথ্য নতুন করে সাজাবেন?", "Reset the demo data?")
    val demoResetExplain = tr(
        "ডেমোতে যা যোগ বা বদল করা হয়েছে সব মুছে নতুন নমুনা তথ্য বসবে। আসল দোকানের কিছু বদলাবে না।",
        "Everything added or changed in the demo is cleared and fresh sample data is filled in. Nothing in the real shop changes.",
    )
    val cancel = tr("বাতিল", "Cancel")
    val allTools = tr("সব টুল", "All tools")
    val language = tr("ভাষা", "Language")
    val languageValue = tr("বাংলা", "English")
    val switchLanguage = tr("English-এ বদলান", "Switch to বাংলা")
    val appVersion = tr("অ্যাপ সংস্করণ", "App version")

    val noPermissionTitle = tr("অনুমতি নেই", "No permission")
    val noPermissionBody = tr(
        "এই পাতাটি খোলার অনুমতি আপনার ভূমিকায় নেই। দরকার হলে মালিককে জিজ্ঞেস করুন।",
        "Your role doesn't allow this page. Ask the owner if you need it.",
    )
    val toAdminHome = tr("অ্যাডমিন হোমে যান", "Go to admin home")

    fun error(error: SignInError): LocalizedText = when (error) {
        SignInError.WRONG_DETAILS -> tr("মোবাইল নম্বর/ইউজারনেম বা পাসওয়ার্ড ঠিক নয়।", "The mobile number, username or password is wrong.")
        SignInError.EMAIL_NOT_CONFIRMED -> tr(
            "এই অ্যাকাউন্টের ইমেল এখনও নিশ্চিত করা হয়নি।",
            "This account's email hasn't been confirmed yet.",
        )
        SignInError.NOT_ADMIN -> tr(
            "এই অ্যাকাউন্টে অ্যাডমিন অনুমতি নেই। মালিককে কর্মী তালিকায় যোগ করতে বলুন।",
            "This account doesn't have admin access. Ask the owner to add you under Staff.",
        )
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
