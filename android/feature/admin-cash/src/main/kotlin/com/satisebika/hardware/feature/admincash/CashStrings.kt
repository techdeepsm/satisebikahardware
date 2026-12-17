package com.satisebika.hardware.feature.admincash

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.ExpenseCategories
import com.satisebika.hardware.core.model.LocalizedText

internal object CashStrings {
    // Cash close
    val title = tr("দিনের হিসাব মেলানো", "Daily cash close")
    val subtitle = tr("দিনের শেষে ক্যাশবাক্স গুনে মিলিয়ে নিন", "Count the cash box at the end of the day")
    val previousDay = tr("আগের দিন", "Previous day")
    val nextDay = tr("পরের দিন", "Next day")
    val today = tr("আজ", "Today")
    val cashSales = tr("নগদ বিক্রি", "Cash sales")
    val upiSales = tr("UPI বিক্রি", "UPI sales")
    val cashExpenses = tr("নগদ খরচ", "Cash expenses")
    val cashPurchases = tr("মাল কেনায় নগদ", "Cash paid for stock")
    fun bills(n: String) = tr("$n টি বিল", "$n bills")
    val opening = tr("সকালে বাক্সে ছিল", "Cash at opening")
    val openingHelp = tr("আগের দিনের গোনা টাকা নিজে বসে। দরকারে বদলান।", "Filled from the last count. Change it if needed.")
    val expected = tr("বাক্সে থাকার কথা", "Should be in the box")
    val counted = tr("গুনে পেলেন", "Cash counted")
    val note = tr("নোট (ইচ্ছে হলে)", "Note (optional)")
    val matched = tr("পুরো মিলেছে", "It matches")
    fun extra(amount: String) = tr("$amount বেশি", "$amount extra")
    fun short(amount: String) = tr("$amount কম", "$amount short")
    val closeDay = tr("দিন বন্ধ করুন", "Close the day")
    val updateClose = tr("হিসাব আবার সেভ করুন", "Save the close again")
    fun closedBy(who: String) = tr("বন্ধ করেছেন $who", "Closed by $who")
    val closedSaved = tr("দিনের হিসাব সেভ হয়েছে", "Day closed")
    val badOpening = tr("সকালের টাকা ঠিক করে লিখুন।", "Enter the opening cash.")
    val badCounted = tr("গোনা টাকা লিখুন।", "Enter the cash you counted.")
    val pastCloses = tr("আগের হিসাব", "Past closes")
    val noCloses = tr("এখনও কোনো দিন বন্ধ করা হয়নি।", "No day has been closed yet.")

    // Expenses
    val expensesTitle = tr("খরচ", "Expenses")
    val expensesSubtitle = tr("দোকানের ভাড়া, বিল, মজুরি সব এক জায়গায়", "Rent, bills, wages and more in one place")
    val add = tr("খরচ লিখুন", "Add expense")
    val week = tr("৭ দিন", "7 days")
    val month = tr("৩০ দিন", "30 days")
    val total = tr("মোট খরচ", "Total spent")
    val fromCash = tr("বাক্স থেকে", "From cash box")
    val noExpenses = tr("এই সময়ে কোনো খরচ নেই।", "No expenses in this time.")
    val addTitle = tr("নতুন খরচ", "New expense")
    val date = tr("তারিখ", "Date")
    val category = tr("কীসের খরচ", "What for")
    val amount = tr("টাকা", "Amount")
    val paidFrom = tr("কোথা থেকে দিলেন", "Paid from")
    val paidCash = tr("ক্যাশবাক্স", "Cash box")
    val paidOther = tr("UPI / ব্যাংক", "UPI / bank")
    val save = tr("সেভ করুন", "Save")
    val cancel = tr("বাতিল", "Cancel")
    val badAmount = tr("টাকার অঙ্ক লিখুন।", "Enter the amount.")
    val delete = tr("মুছুন", "Delete")
    val deleteTitle = tr("খরচটি মুছবেন?", "Delete this expense?")
    val deleteHelp = tr("মুছলে আর ফেরত আসবে না।", "This can't be undone.")
    val keep = tr("রাখুন", "Keep it")

    fun categoryName(key: String): LocalizedText = when (key) {
        ExpenseCategories.RENT -> tr("ভাড়া", "Rent")
        ExpenseCategories.ELECTRICITY -> tr("বিদ্যুৎ", "Electricity")
        ExpenseCategories.WAGES -> tr("মজুরি", "Wages")
        ExpenseCategories.TRANSPORT -> tr("গাড়ি ভাড়া", "Transport")
        ExpenseCategories.TEA_SNACKS -> tr("চা-জলখাবার", "Tea and snacks")
        ExpenseCategories.REPAIRS -> tr("মেরামত", "Repairs")
        else -> tr("অন্যান্য", "Other")
    }
}
