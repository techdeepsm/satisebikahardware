package com.satisebika.hardware.feature.adminstaff

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AuditAction
import com.satisebika.hardware.core.model.LocalizedText

internal object StaffStrings {
    val title = tr("কর্মী", "Staff")
    val subtitle = tr("কে অ্যাডমিন খুলতে পারবেন এবং কী করতে পারবেন", "Who can open admin, and what they can do")
    val howTitle = tr("নতুন কর্মী যোগ করার নিয়ম", "How adding staff works")
    val howBody = tr(
        "১. এখানে কর্মীর মোবাইল নম্বর বা ইউজারনেম আর ভূমিকা যোগ করুন।\n২. নিচে \"লগইনের অপেক্ষায়\" তালিকায় ৬ অঙ্কের একটি কোড দেখাবে। কোডটি কর্মীকে দিন।\n৩. কর্মী অ্যাডমিন অ্যাপে \"নিজের লগইন তৈরি করুন\" খুলে মোবাইল নম্বর বা ইউজারনেম, কোড আর নিজের পাসওয়ার্ড দেবেন।",
        "1. Add the staff member's mobile number or username and their role here.\n2. A 6-digit code shows under \"Waiting for their login\" below. Give them the code.\n3. They open \"Make your login\" in the admin app and enter the mobile number or username, the code and a password of their own.",
    )
    val people = tr("কর্মীরা", "People")
    val waiting = tr("লগইনের অপেক্ষায়", "Waiting for their login")
    val waitingHelp = tr(
        "কোড দিয়ে লগইন তৈরি করলেই এঁরা নিজে থেকে কর্মী তালিকায় চলে আসবেন। কোডটি শুধু তাঁকেই দিন।",
        "They join the list by themselves once they make their login with the code. Give the code only to them.",
    )
    val you = tr("আপনি", "You")
    val off = tr("বন্ধ", "Switched off")
    val add = tr("কর্মী যোগ করুন", "Add staff")
    val addTitle = tr("নতুন কর্মী", "New staff member")
    val editTitle = tr("কর্মীর তথ্য", "Staff member")
    val email = tr("মোবাইল নম্বর বা ইউজারনেম", "Mobile number or username")
    val joinCode = tr("লগইন কোড", "Join code")
    val name = tr("নাম (ঐচ্ছিক)", "Name (optional)")
    val role = tr("ভূমিকা", "Role")
    val emailInvalid = tr(
        "সঠিক ১০ অঙ্কের মোবাইল নম্বর, বা ৩ থেকে ২০ অক্ষরের ইউজারনেম দিন (ইংরেজি ছোট হাতের অক্ষর দিয়ে শুরু)।",
        "Enter a 10-digit mobile number, or a username of 3 to 20 characters starting with a small English letter.",
    )
    val roleMissing = tr("একটি ভূমিকা বেছে নিন।", "Please pick a role.")
    val addButton = tr("যোগ করুন", "Add")
    val adding = tr("যোগ হচ্ছে…", "Adding…")
    val activeSwitch = tr("অ্যাডমিনে ঢুকতে পারবেন", "Can open admin")
    val activeHelp = tr("বন্ধ করলে তথ্য থাকবে, কিন্তু ঢুকতে পারবেন না।", "Switch off to keep their details but stop access.")
    val selfNote = tr(
        "নিজের ভূমিকা বা প্রবেশ এখান থেকে বদলানো যায় না, যাতে ভুল করে নিজেই আটকে না যান।",
        "You can't change your own role or access here, so you can't lock yourself out by mistake.",
    )
    val lastManager = tr(
        "অন্তত একজন সক্রিয় ব্যক্তির কাছে কর্মী সামলানোর অনুমতি থাকতে হবে।",
        "At least one active person must keep permission to manage staff.",
    )
    val remove = tr("সরিয়ে দিন", "Remove")
    val removeTitle = tr("এই কর্মীকে সরাবেন?", "Remove this staff member?")
    val removeBody = tr(
        "এঁর অ্যাডমিন প্রবেশ সঙ্গে সঙ্গে বন্ধ হবে। লগইনটি থাকবে, পরে আবার যোগ করা যাবে।",
        "Their admin access ends at once. Their login stays, so you can add them again later.",
    )
    val cancelInvite = tr("বাতিল করুন", "Cancel invite")
    val cancelInviteTitle = tr("এই আমন্ত্রণ বাতিল করবেন?", "Cancel this invite?")
    val cancelInviteBody = tr(
        "এই লগইনে আর অ্যাডমিনে ঢোকা যাবে না, আর কোডটিও কাজ করবে না।",
        "This login won't open admin, and the code stops working.",
    )
    val keep = tr("রেখে দিন", "Keep it")
    val emptyPeople = tr("এখনও কোনো কর্মী নেই।", "No staff yet.")
    val addedDone = tr("কর্মী যোগ হয়েছে। এখন লগইন করতে পারবেন।", "Added. They can sign in now.")
    val invitedDone = tr("যোগ হয়েছে। নিচের কোডটি কর্মীকে দিন।", "Added. Give them the code shown below.")
    val alreadyDone = tr("এই লগইন আগে থেকেই কর্মী তালিকায় আছে।", "This login is already on the staff list.")
    val removedDone = tr("কর্মী সরানো হয়েছে", "Removed")
    val inviteCancelledDone = tr("আমন্ত্রণ বাতিল হয়েছে", "Invite cancelled")
}

internal object RolesStrings {
    val title = tr("ভূমিকা", "Roles")
    val subtitle = tr("প্রতিটি ভূমিকায় কী কী করা যায়", "What each role can do")
    val builtIn = tr("মূল ভূমিকা", "Built in")
    fun permissionCount(count: String) = tr("$count টি অনুমতি", "$count permissions")
    fun peopleCount(count: String) = tr("$count জন", "$count people")
    val add = tr("নতুন ভূমিকা", "New role")
    val newTitle = tr("নতুন ভূমিকা", "New role")
    val editTitle = tr("ভূমিকা বদলান", "Edit role")
    val nameBn = tr("নাম (বাংলা)", "Name (Bengali)")
    val nameEn = tr("নাম (ইংরেজি)", "Name (English)")
    val nameMissing = tr("একটি নাম দিন।", "Please give it a name.")
    val noPermissions = tr("অন্তত একটি অনুমতি বেছে নিন।", "Please pick at least one permission.")
    val permissions = tr("অনুমতি", "Permissions")
    val ownerNote = tr(
        "মূল ভূমিকা মোছা যায় না। অন্তত একজনের কাছে কর্মী সামলানোর অনুমতি থাকতেই হবে।",
        "Built-in roles can't be deleted, and someone must always keep permission to manage staff.",
    )
    val saveRole = tr("ভূমিকা সেভ করুন", "Save role")
    val delete = tr("মুছে ফেলুন", "Delete")
    val deleteTitle = tr("এই ভূমিকা মুছবেন?", "Delete this role?")
    val deleteBody = tr("এই ভূমিকায় কেউ নেই, তাই মুছলে কারও প্রবেশ বদলাবে না।", "Nobody holds this role, so deleting it changes nobody's access.")
    val inUse = tr("এই ভূমিকায় কর্মী আছেন। মোছার আগে তাঁদের অন্য ভূমিকা দিন।", "People hold this role. Give them another role before deleting it.")
    val empty = tr("কোনো ভূমিকা নেই।", "No roles.")
    val savedDone = tr("ভূমিকা সেভ হয়েছে", "Role saved")
    val deletedDone = tr("ভূমিকা মোছা হয়েছে", "Role deleted")
}

internal object ActivityStrings {
    val title = tr("কাজের খাতা", "Activity log")
    val subtitle = tr("অ্যাডমিনে কে কখন কী বদলেছেন", "Who changed what in admin, and when")
    val empty = tr("এখনও কিছু বদলানো হয়নি।", "Nothing has been changed yet.")
    val system = tr("নিজে থেকে", "Automatic")
    val loadMore = tr("আরও পুরোনো দেখুন", "Show older")
    val end = tr("এর আগে আর কিছু নেই।", "Nothing older.")
    val showChanges = tr("কী বদলেছে দেখুন", "Show what changed")
    val hideChanges = tr("লুকান", "Hide")
    val emptyValue = tr("(খালি)", "(empty)")

    fun action(action: AuditAction): LocalizedText = when (action) {
        AuditAction.INSERT -> tr("যোগ করেছেন", "added")
        AuditAction.UPDATE -> tr("বদলেছেন", "changed")
        AuditAction.DELETE -> tr("মুছেছেন", "deleted")
    }

    fun table(name: String): LocalizedText = when (name) {
        "store_settings" -> tr("দোকানের সেটিংস", "Shop settings")
        "categories" -> tr("বিভাগ", "Category")
        "products" -> tr("পণ্য", "Product")
        "product_variants" -> tr("পণ্যের মাপ", "Product size")
        "banners" -> tr("ব্যানার", "Banner")
        "notices" -> tr("নোটিস", "Notice")
        "feature_flags" -> tr("ফিচার", "Feature")
        "home_sections" -> tr("হোম পাতা", "Home page")
        "roles" -> tr("ভূমিকা", "Role")
        "admins" -> tr("কর্মী", "Staff member")
        "staff_invites" -> tr("কর্মী আমন্ত্রণ", "Staff invite")
        "enquiries" -> tr("জিজ্ঞাসা", "Enquiry")
        else -> tr(name, name)
    }
}
