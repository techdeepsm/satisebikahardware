package com.satisebika.hardware.feature.adminsales

import com.satisebika.hardware.core.localisation.tr

internal object SalesStrings {
    // Bills list
    val title = tr("বিক্রি", "Sales")
    val subtitle = tr("বিল কাটুন, আজকের বিক্রি দেখুন", "Make bills and see today's sales")
    val newBill = tr("নতুন বিল", "New bill")
    val today = tr("আজ", "Today")
    val week = tr("৭ দিন", "7 days")
    val month = tr("৩০ দিন", "30 days")
    val salesTotal = tr("মোট বিক্রি", "Sales")
    val billCount = tr("বিল", "Bills")
    val profit = tr("লাভ", "Profit")
    val dueTotal = tr("বাকি", "Due")
    val noBills = tr("এই সময়ে কোনো বিল নেই।", "No bills in this time.")
    val walkIn = tr("খুচরো খদ্দের", "Walk-in customer")
    val cancelled = tr("বাতিল", "Cancelled")
    fun moreItems(first: String, more: String) = tr("$first ও আরও $more টি", "$first and $more more")
    fun billNo(n: String) = tr("বিল #$n", "Bill #$n")

    // New bill
    val newTitle = tr("নতুন বিল", "New bill")
    val newSubtitle = tr("বিক্রি সেভ হলে স্টক নিজে কমবে", "Stock goes down by itself when you save")
    val items = tr("মাল", "Items")
    val addItem = tr("মাল যোগ করুন", "Add an item")
    val scan = tr("স্ক্যান", "Scan")
    val scanUnavailable = tr("এই ফোনে স্ক্যানার চালু করা গেল না।", "The scanner couldn't start on this phone.")
    fun scanNotFound(code: String) = tr("$code বারকোডে কোনো পণ্য নেই।", "No product has the barcode $code.")
    fun scanOut(code: String) = tr("$code পণ্যটি দোকানে শেষ।", "The product $code is out of stock.")
    val pickItem = tr("পণ্য বাছুন", "Pick a product")
    val searchHint = tr("নাম, ব্র্যান্ড বা বারকোড", "Name, brand or barcode")
    val qty = tr("কত", "Quantity")
    val price = tr("একটির দাম", "Price of one")
    val remove = tr("সরান", "Remove")
    fun left(qty: String) = tr("দোকানে আছে $qty", "$qty in the shop")
    val notCounted = tr("গোনা হয়নি", "Not counted")
    fun tooMany(qty: String) = tr("আছে মাত্র $qty", "Only $qty left")
    val outOfStock = tr("শেষ", "Out")
    val customer = tr("খদ্দেরের নাম (ইচ্ছে হলে)", "Customer name (optional)")
    val customerPhone = tr("খদ্দেরের ফোন (ইচ্ছে হলে)", "Customer phone (optional)")
    val subtotal = tr("মালের দাম", "Items")
    val discount = tr("ছাড়", "Discount")
    val total = tr("মোট", "Total")
    val payment = tr("টাকা কীভাবে", "How it was paid")
    val cash = tr("নগদ", "Cash")
    val upi = tr("UPI", "UPI")
    val due = tr("বাকি (ধার)", "Due (credit)")
    val payHelp = tr(
        "ফাঁকা ঘর বাকি টাকা নিজে নেবে। সব নগদ হলে কিছু লিখতে হবে না।",
        "A blank box takes what is left. For all cash, leave them blank.",
    )
    val note = tr("নোট (ইচ্ছে হলে)", "Note (optional)")
    val save = tr("বিল সেভ করুন", "Save bill")
    val needItems = tr("অন্তত একটি মাল যোগ করুন।", "Add at least one item.")
    val fixLines = tr("লাল দাগ দেওয়া ঘরগুলো ঠিক করুন।", "Fix the boxes marked in red.")
    val badDiscount = tr("ছাড় মোটের বেশি হতে পারে না।", "The discount can't be more than the bill.")
    val badSplit = tr("নগদ, UPI আর বাকি মিলে মোটের সমান হতে হবে।", "Cash, UPI and due must add up to the total.")
    val needCustomer = tr("বাকি থাকলে খদ্দেরের নাম বা ফোন লিখুন।", "Add the customer's name or phone when there is money due.")
    fun saved(no: String, total: String) = tr("বিল #$no সেভ হয়েছে। মোট $total", "Bill #$no saved. Total $total")
    fun savedProfit(profit: String) = tr("লাভ $profit", "profit $profit")

    // One bill
    val billTitle = tr("বিল", "Bill")
    val by = tr("কেটেছেন", "Made by")
    val paidCash = tr("নগদ", "Cash")
    val paidUpi = tr("UPI", "UPI")
    val paidDue = tr("বাকি", "Due")
    val costUnknown = tr("কিছু মালের কেনা দাম জানা নেই, তাই লাভ পুরো নয়।", "Some items have no cost yet, so the profit is not complete.")
    val cancelBill = tr("বিল বাতিল করুন", "Cancel bill")
    val cancelTitle = tr("বিলটি বাতিল করবেন?", "Cancel this bill?")
    val cancelHelp = tr(
        "গোনা মাল আবার স্টকে ফিরবে। বিলটি তালিকায় \"বাতিল\" হয়ে থাকবে, মুছবে না।",
        "Counted items go back into stock. The bill stays in the list marked cancelled.",
    )
    val reason = tr("কারণ (ইচ্ছে হলে)", "Reason (optional)")
    val keep = tr("রাখুন", "Keep it")
    val cancelDone = tr("বিল বাতিল হয়েছে", "Bill cancelled")
    fun cancelledBecause(reason: String) = tr("বাতিল: $reason", "Cancelled: $reason")

    // Reports
    val reportsTitle = tr("হিসাব", "Reports")
    val reportsSubtitle = tr("বিক্রি, লাভ আর কোন মাল চলছে", "Sales, profit and what sells")
    val thisWeek = tr("এই সপ্তাহ", "This week")
    val thisMonth = tr("এই মাস", "This month")
    val lastMonth = tr("গত মাস", "Last month")
    val grossProfit = tr("মালে লাভ", "Profit on items")
    val expenses = tr("খরচ", "Expenses")
    val netProfit = tr("হাতে লাভ", "Profit after expenses")
    val discounts = tr("ছাড় দেওয়া", "Discounts given")
    val byDay = tr("দিনে দিনে বিক্রি", "Sales by day")
    val top = tr("সবচেয়ে বেশি বিক্রি", "Top sellers")
    val noTop = tr("এই সময়ে কিছু বিক্রি হয়নি।", "Nothing sold in this time.")
    val slow = tr("৬০ দিনে বিক্রি হয়নি", "No sale in 60 days")
    val slowHelp = tr("এগুলো দোকানে পড়ে আছে, দাম আটকে আছে।", "These sit on the shelf with money tied up.")
    val noSlow = tr("সব গোনা মাল ৬০ দিনের মধ্যে বিক্রি হয়েছে।", "Every counted product sold in the last 60 days.")
    val stockValue = tr("এখন স্টকের দাম (কেনা দামে)", "Stock value now, at cost")
    fun uncosted(n: String) = tr(
        "$n টি বিক্রি হওয়া মালের কেনা দাম জানা নেই, তাই লাভ কম-বেশি হতে পারে। স্টকে পণ্য গুনে কেনা দাম লিখুন।",
        "$n items sold had no cost, so profit may be off. Count products and add their cost under Stock.",
    )
    val download = tr("এক্সেলে নিন", "Download for Excel")
    val downloaded = tr("ফাইল সেভ হয়েছে", "File saved")
    val downloadFailed = tr("ফাইল সেভ হয়নি", "Couldn't save the file")
    fun qtySold(qty: String) = tr("$qty বিক্রি", "$qty sold")
    fun lastSold(date: String) = tr("শেষ বিক্রি $date", "last sold $date")
    val neverSold = tr("কখনো বিক্রি হয়নি", "never sold")
    fun onShelfWorth(qty: String, value: String) = tr("$qty আছে · $value", "$qty on the shelf · $value")
}
