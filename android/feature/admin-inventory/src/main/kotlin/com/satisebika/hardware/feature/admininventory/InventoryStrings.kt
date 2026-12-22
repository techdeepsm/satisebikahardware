package com.satisebika.hardware.feature.admininventory

import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.MovementKind
import com.satisebika.hardware.core.model.PaidFrom
import com.satisebika.hardware.core.model.StockAdjustKind

internal object InventoryStrings {
    // Stock list
    val title = tr("স্টক", "Stock")
    val subtitle = tr("কোন মাল কত আছে, কী ফুরোচ্ছে", "What you have and what is running out")
    val stockIn = tr("মাল এল", "Stock in")
    val searchHint = tr("নাম, ব্র্যান্ড বা বারকোড", "Name, brand or barcode")
    val all = tr("সব", "All")
    val low = tr("কম আছে", "Running low")
    val out = tr("শেষ", "Out")
    val notCounted = tr("গোনা হয়নি", "Not counted")
    val counted = tr("গোনা হয়েছে", "Counted")
    val stockValue = tr("স্টকের দাম (কেনা দামে)", "Stock value at cost")
    val needCount = tr(
        "এখনও কিছু পণ্য গোনা হয়নি। একটি পণ্যে ঢুকে \"গুনে লিখুন\" চাপলে তার পর থেকে বিক্রি ও মাল আসায় স্টক নিজে বদলাবে।",
        "Some products aren't counted yet. Open one and tap \"Count\"; from then on sales and stock in change it by themselves.",
    )
    val empty = tr("এখনও কোনো পণ্য নেই।", "No products yet.")
    val emptyFiltered = tr("এই খোঁজে কিছু মেলেনি।", "Nothing matches this search.")
    val giveBarcodes = tr("সব পণ্যে বারকোড দিন", "Give every product a barcode")
    fun barcodesDone(n: String) = tr("${n}টি পণ্যে নতুন বারকোড দেওয়া হল", "$n products got a new barcode")
    fun countedLine(counted: String, total: String) = tr("$total টির মধ্যে $counted টি গোনা", "$counted of $total counted")
    fun lowCount(n: String) = tr("$n টি কম", "$n low")
    fun outCount(n: String) = tr("$n টি শেষ", "$n out")
    val labelOnly = tr("শুধু লেবেল", "Label only")
    val scan = tr("ক্যামেরায় বারকোড পড়ুন", "Scan a barcode")
    val scanUnavailable = tr("এই ফোনে স্ক্যানার চালু করা গেল না।", "The scanner couldn't start on this phone.")
    fun scanNoMatch(code: String) = tr("$code বারকোডে কোনো পণ্য নেই।", "No product has the barcode $code.")
    val printLabels = tr("বারকোড লেবেল ছাপুন", "Print barcode labels")

    // Labels
    val labelsTitle = tr("বারকোড লেবেল", "Barcode labels")
    val labelsSubtitle = tr("A4 পাতায় ২৪টি স্টিকার। PDF সেভ করে ছাপুন।", "24 stickers on an A4 sheet. Save the PDF and print it.")
    val selectAll = tr("সব বাছুন", "Select all")
    val selectNone = tr("কিছুই না", "Clear")
    val copies = tr("কপি", "Copies")
    val withPrice = tr("দাম ছাপুন", "Print the price")
    val noBarcodes = tr("কোনো পণ্যে এখনও বারকোড নেই। স্টক পাতায় \"সব পণ্যে বারকোড দিন\" চাপুন।", "No product has a barcode yet. Tap \"Give every product a barcode\" on the Stock page.")
    fun makePdf(n: String) = tr("PDF বানান ($n টি লেবেল)", "Make PDF ($n labels)")
    fun pdfSaved(n: String) = tr("$n টি লেবেলের PDF সেভ হয়েছে", "PDF with $n labels saved")
    val pdfFailed = tr("PDF সেভ করা গেল না। আবার চেষ্টা করুন।", "The PDF couldn't be saved. Try again.")

    // Product history
    val history = tr("আসা-যাওয়ার খাতা", "History")
    val noHistory = tr("এখনও কিছু লেখা হয়নি।", "Nothing recorded yet.")
    val onShelf = tr("দোকানে আছে", "In the shop")
    val sold30 = tr("৩০ দিনে বিক্রি", "Sold in 30 days")
    val bought30 = tr("৩০ দিনে এসেছে", "Came in, 30 days")
    val avgCost = tr("গড় কেনা দাম", "Average cost")
    val reorderLevel = tr("কম ধরা হবে যখন", "Low at")
    val barcode = tr("বারকোড", "Barcode")
    val sellPrice = tr("বিক্রির দাম", "Selling price")
    val settings = tr("সেটিং", "Settings")
    val notTrackedYet = tr(
        "এই পণ্যটি এখনও গোনা হয়নি, তাই দোকানের পাতায় শুধু হাতে দেওয়া লেবেল দেখায়। এখন কত আছে গুনে লিখুন।",
        "This product isn't counted yet, so the shop shows only its hand-set label. Count what you have now.",
    )
    fun adjustTitle(kind: StockAdjustKind): LocalizedText = when (kind) {
        StockAdjustKind.COUNT -> tr("গুনে লিখুন", "Count")
        StockAdjustKind.ADJUST -> tr("কম-বেশি করুন", "Adjust")
        StockAdjustKind.DAMAGE -> tr("নষ্ট / হারানো", "Damaged or lost")
        StockAdjustKind.RETURN -> tr("ফেরত এল", "Customer return")
    }
    fun adjustHelp(kind: StockAdjustKind): LocalizedText = when (kind) {
        StockAdjustKind.COUNT -> tr("দোকানে এখন ঠিক কত আছে লিখুন।", "Type how many are in the shop right now.")
        StockAdjustKind.ADJUST -> tr("যোগ করতে ৫, কমাতে -৫ লিখুন।", "Type 5 to add or -5 to take away.")
        StockAdjustKind.DAMAGE -> tr("কতগুলো নষ্ট হল বা হারাল।", "How many broke or went missing.")
        StockAdjustKind.RETURN -> tr("গ্রাহক কতগুলো ফেরত দিলেন।", "How many a customer brought back.")
    }
    val quantity = tr("পরিমাণ", "Quantity")
    val note = tr("নোট (ইচ্ছে হলে)", "Note (optional)")
    val badQty = tr("ঠিক পরিমাণ লিখুন, যেমন ১০ বা ২.৫", "Type a quantity such as 10 or 2.5")
    val badMoney = tr("ঠিক টাকা লিখুন, যেমন ৪২০ বা ৪২০.৫০", "Type an amount such as 420 or 420.50")
    val costHelp = tr(
        "আগে থেকে থাকা মালের কেনা দাম। পরে মাল এলে এটি নিজে থেকে গড় হয়ে যাবে।",
        "What the stock already in the shop cost you. Stock in keeps it averaged after this.",
    )
    val reorderHelp = tr("এর সমান বা কম থাকলে \"কম আছে\" দেখাবে।", "At or below this, it shows as running low.")
    val barcodeHelp = tr("ফাঁকা রাখলে বারকোড মুছে যাবে।", "Leave blank to remove the barcode.")
    fun kind(kind: MovementKind): LocalizedText = when (kind) {
        MovementKind.PURCHASE -> tr("মাল এল", "Stock in")
        MovementKind.SALE -> tr("বিক্রি", "Sale")
        MovementKind.COUNT -> tr("গোনা", "Count")
        MovementKind.ADJUST -> tr("কম-বেশি", "Adjusted")
        MovementKind.DAMAGE -> tr("নষ্ট", "Damaged")
        MovementKind.RETURN -> tr("ফেরত", "Returned")
        MovementKind.VOID -> tr("বিল বাতিল", "Bill cancelled")
    }
    fun after(qty: String) = tr("এর পরে $qty", "then $qty")
    fun atCost(cost: String) = tr("কেনা $cost", "cost $cost")
    fun atPrice(price: String) = tr("বিক্রি $price", "at $price")
    val saved = tr("সেভ হয়েছে", "Saved")

    // Stock in
    val stockInTitle = tr("মাল এল", "Stock in")
    val stockInSubtitle = tr("সাপ্লায়ারের বিল থেকে লিখুন, স্টক নিজে বাড়বে", "Copy it from the supplier's bill; stock goes up by itself")
    val supplier = tr("সাপ্লায়ার", "Supplier")
    val supplierPhone = tr("সাপ্লায়ারের ফোন (ইচ্ছে হলে)", "Supplier phone (optional)")
    val invoiceNo = tr("বিল নম্বর (ইচ্ছে হলে)", "Bill number (optional)")
    val date = tr("তারিখ", "Date")
    val items = tr("মাল", "Items")
    val addItem = tr("মাল যোগ করুন", "Add an item")
    val pickItem = tr("পণ্য বাছুন", "Pick a product")
    val qtyLabel = tr("কত এল", "Quantity")
    val unitCost = tr("একটির কেনা দাম", "Cost of one")
    val remove = tr("সরান", "Remove")
    val total = tr("মোট", "Total")
    val paid = tr("এখন দেওয়া হল", "Paid now")
    val paidHelp = tr("পুরো দেওয়া হলে মোটের সমান রাখুন।", "Keep it equal to the total when paid in full.")
    fun paidFrom(from: PaidFrom): LocalizedText = when (from) {
        PaidFrom.CASH -> tr("দোকানের ক্যাশ থেকে", "From the shop's cash")
        PaidFrom.OTHER -> tr("অন্যভাবে (UPI, ব্যাংক)", "Other (UPI, bank)")
    }
    val save = tr("সেভ করুন, স্টক বাড়ান", "Save and add to stock")
    val needItems = tr("অন্তত একটি মাল যোগ করুন।", "Add at least one item.")
    val fixLines = tr("লাল দাগ দেওয়া ঘরগুলো ঠিক করুন।", "Fix the boxes marked in red.")
    val paidTooMuch = tr("দেওয়া টাকা মোটের বেশি হতে পারে না।", "Paid can't be more than the total.")
    fun stockInDone(total: String) = tr("সেভ হয়েছে। মোট $total, স্টক বেড়েছে।", "Saved. Total $total, stock updated.")
    val recent = tr("গত ৩০ দিনে যা এসেছে", "Stock in, last 30 days")
    val noRecent = tr("গত ৩০ দিনে কিছু আসেনি।", "Nothing came in during the last 30 days.")
    fun dueLeft(amount: String) = tr("বাকি $amount", "$amount still to pay")
    fun itemCount(n: String) = tr("${n}টি মাল", "$n items")
    val noSupplier = tr("সাপ্লায়ার লেখা নেই", "No supplier named")
    val takeOpen = tr("স্টক গোনা (স্ক্যান করে)", "Stock-take (scan and count)")
    val takeTitle = tr("স্টক গোনা", "Stock-take")
    val takeSubtitle = tr("দোকান ঘুরে প্রতিটা মাল স্ক্যান করুন। একবার স্ক্যান মানে ১টা।", "Walk the shop and scan each item. One scan counts one.")
    val takeScan = tr("স্ক্যান করুন", "Scan")
    fun takeUnknown(code: String) = tr("$code কোডের কোনো মাল নেই। নিচে নাম দিয়ে খুঁজুন।", "No item has the code $code. Find it by name below.")
    val takeFind = tr("নাম দিয়ে খুঁজে যোগ করুন", "Find by name to add")
    val takeAddOne = tr("১টা যোগ", "Add one")
    val takeMinus = tr("১টা কম", "One less")
    val takeRemove = tr("বাদ দিন", "Remove")
    fun takeCounted(n: String) = tr("গোনা হয়েছে: ${n}টি মাল", "Counted: $n items")
    val takeNotTracked = tr("অ্যাপে গোনা নেই", "Not counted in the app yet")
    val takeMatches = tr("অ্যাপের সাথে মিলছে", "Matches the app")
    fun takeApp(n: String) = tr("অ্যাপে আছে $n", "App says $n")
    fun takeCheck(n: String) = tr("মিলিয়ে দেখুন ($n টি আলাদা)", "Check ($n different)")
    val takeReviewTitle = tr("যা মিলছে না", "What doesn't match")
    val takeReviewBody = tr("সেভ করলে অ্যাপের স্টক আপনার গোনা সংখ্যা হয়ে যাবে।", "Saving sets the app's stock to what you counted.")
    val takeAllMatch = tr("সব মিলে গেছে। কিছু বদলাতে হবে না।", "Everything matches. Nothing to change.")
    fun takeFailed(n: String) = tr("${n}টি সেভ হয়নি। আবার চেষ্টা করুন।", "$n couldn't be saved. Try again.")
    val takeKeepCounting = tr("আরও গুনব", "Keep counting")
    fun takeSave(n: String) = tr("${n}টি সেভ করুন", "Save $n")
    val takeSaving = tr("সেভ হচ্ছে…", "Saving…")
    fun takeSaved(n: String) = tr("${n}টি মালের স্টক ঠিক করা হয়েছে", "Stock updated for $n items")
    val takeDone = tr("ঠিক আছে", "Done")
}
