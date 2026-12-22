package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.common.SearchMatcher
import com.satisebika.hardware.core.model.InventoryItem
import com.satisebika.hardware.core.model.Product

/**
 * The words a hardware shop uses, in English and Bengali, so a product name typed in one
 * language can be written in the other. Words not listed are kept as typed (brand names
 * and sizes are often written the same way in both).
 */
object HardwareWords {
    private val pairs: List<Pair<String, String>> = listOf(
        "cement" to "সিমেন্ট", "rod" to "রড", "pipe" to "পাইপ", "tank" to "ট্যাঙ্ক", "water" to "জলের",
        "paint" to "রং", "wire" to "তার", "cable" to "কেবল", "tap" to "কল", "bend" to "বেন্ড",
        "elbow" to "এলবো", "socket" to "সকেট", "valve" to "ভাল্ভ", "ball" to "বল", "sand" to "বালি",
        "brick" to "ইট", "bricks" to "ইট", "stone" to "পাথর", "chips" to "চিপস", "tile" to "টাইল",
        "tiles" to "টাইলস", "nail" to "পেরেক", "nails" to "পেরেক", "screw" to "স্ক্রু", "bolt" to "বোল্ট",
        "nut" to "নাট", "hammer" to "হাতুড়ি", "spade" to "কোদাল", "shovel" to "বেলচা", "sickle" to "কাস্তে",
        "steel" to "স্টিল", "iron" to "লোহা", "sheet" to "শিট", "door" to "দরজা", "window" to "জানালা",
        "lock" to "তালা", "hinge" to "কবজা", "handle" to "হাতল", "bucket" to "বালতি", "basin" to "বেসিন",
        "commode" to "কমোড", "toilet" to "টয়লেট", "shower" to "শাওয়ার", "fitting" to "ফিটিং",
        "fittings" to "ফিটিংস", "glue" to "আঠা", "solvent" to "সলভেন্ট", "white" to "সাদা", "black" to "কালো",
        "red" to "লাল", "blue" to "নীল", "green" to "সবুজ", "motor" to "মোটর", "pump" to "পাম্প",
        "seed" to "বীজ", "seeds" to "বীজ", "fertilizer" to "সার", "sprayer" to "স্প্রেয়ার", "hose" to "হোস",
        "pvc" to "পিভিসি", "cpvc" to "সিপিভিসি", "upvc" to "ইউপিভিসি", "gi" to "জিআই", "tmt" to "টিএমটি",
        "opc" to "ওপিসি", "ppc" to "পিপিসি", "kg" to "কেজি", "inch" to "ইঞ্চি", "feet" to "ফুট", "ft" to "ফুট",
        "mm" to "মিমি", "litre" to "লিটার", "liter" to "লিটার", "ltr" to "লিটার", "bag" to "বস্তা",
        "piece" to "পিস", "pcs" to "পিস", "set" to "সেট", "meter" to "মিটার", "metre" to "মিটার",
        "coil" to "কয়েল", "box" to "বাক্স", "packet" to "প্যাকেট", "small" to "ছোট", "big" to "বড়",
        "plastic" to "প্লাস্টিক", "brass" to "পিতল", "copper" to "তামা", "aluminium" to "অ্যালুমিনিয়াম",
        "wood" to "কাঠ", "putty" to "পুটি", "primer" to "প্রাইমার", "distemper" to "ডিস্টেম্পার",
        "enamel" to "এনামেল", "brush" to "ব্রাশ", "roller" to "রোলার", "ladder" to "মই", "rope" to "দড়ি",
        "net" to "জাল", "drum" to "ড্রাম", "gate" to "গেট", "grill" to "গ্রিল", "angle" to "অ্যাঙ্গেল",
        "channel" to "চ্যানেল", "binding" to "বাঁধাই", "concrete" to "কংক্রিট", "mixer" to "মিক্সার",
        "ultratech" to "আলট্রাটেক", "acc" to "এসিসি", "ambuja" to "অম্বুজা", "dalmia" to "ডালমিয়া",
        "birla" to "বিড়লা", "tata" to "টাটা", "jindal" to "জিন্দাল", "shyam" to "শ্যাম", "supreme" to "সুপ্রিম",
        "finolex" to "ফিনোলেক্স", "ashirvad" to "আশীর্বাদ", "sintex" to "সিনটেক্স", "asian" to "এশিয়ান",
        "berger" to "বার্জার", "havells" to "হ্যাভেলস", "anchor" to "অ্যাঙ্কর", "polycab" to "পলিক্যাব",
        "jaquar" to "জাকুয়ার", "hindware" to "হিন্ডওয়্যার", "cera" to "সেরা", "parryware" to "প্যারিওয়্যার",
        "astral" to "অ্যাস্ট্রাল", "prince" to "প্রিন্স", "kisan" to "কিষাণ", "srmb" to "এসআরএমবি",
        "rashmi" to "রশ্মি",
    )

    private val toBn: Map<String, String> = pairs.toMap()
    private val toEn: Map<String, String> = pairs.reversed().associate { (en, bn) -> bn to en }

    /** Written in capitals in English. */
    private val acronyms = setOf("acc", "pvc", "cpvc", "upvc", "gi", "tmt", "opc", "ppc", "srmb")

    /** Units stay in small letters in English. */
    private val smallUnits = setOf("kg", "mm", "ft", "inch", "feet", "litre", "ltr", "pcs")

    /** Brand names, as written in English, for spotting the brand in a name. */
    val brands: Map<String, String> = linkedMapOf(
        "ultratech" to "UltraTech", "acc" to "ACC", "ambuja" to "Ambuja", "dalmia" to "Dalmia", "birla" to "Birla",
        "tata" to "Tata", "jindal" to "Jindal", "shyam" to "Shyam", "supreme" to "Supreme", "finolex" to "Finolex",
        "ashirvad" to "Ashirvad", "sintex" to "Sintex", "asian" to "Asian Paints", "berger" to "Berger",
        "havells" to "Havells", "anchor" to "Anchor", "polycab" to "Polycab", "jaquar" to "Jaquar",
        "hindware" to "Hindware", "cera" to "Cera", "parryware" to "Parryware", "astral" to "Astral",
        "prince" to "Prince", "kisan" to "Kisan", "srmb" to "SRMB", "rashmi" to "Rashmi",
    )

    /** The usual selling unit (Bengali, English) for a kind of product. */
    private val units: Map<String, Pair<String, String>> = mapOf(
        "cement" to ("বস্তা" to "bag"), "fertilizer" to ("বস্তা" to "bag"), "rod" to ("কেজি" to "kg"),
        "nail" to ("কেজি" to "kg"), "nails" to ("কেজি" to "kg"), "binding" to ("কেজি" to "kg"),
        "pipe" to ("পিস" to "piece"), "tank" to ("পিস" to "piece"), "tile" to ("পিস" to "piece"),
        "tiles" to ("পিস" to "piece"), "paint" to ("লিটার" to "litre"), "primer" to ("লিটার" to "litre"),
        "distemper" to ("লিটার" to "litre"), "enamel" to ("লিটার" to "litre"), "wire" to ("কয়েল" to "coil"),
        "cable" to ("মিটার" to "metre"), "seed" to ("প্যাকেট" to "packet"), "seeds" to ("প্যাকেট" to "packet"),
        "putty" to ("কেজি" to "kg"), "brick" to ("পিস" to "piece"), "bricks" to ("পিস" to "piece"),
        "tap" to ("পিস" to "piece"), "valve" to ("পিস" to "piece"), "bend" to ("পিস" to "piece"),
        "elbow" to ("পিস" to "piece"), "socket" to ("পিস" to "piece"),
    )

    private val numberWithUnit = Regex("^(\\d+(?:\\.\\d+)?)([a-z]+)$")

    fun isBengali(text: String): Boolean = text.any { it in '\u0980'..'\u09FF' }

    /** English name to Bengali, word by word. */
    fun toBengali(text: String): String = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { word ->
        val lower = word.lowercase()
        val split = numberWithUnit.matchEntire(lower)
        when {
            split != null -> bnDigits(split.groupValues[1]) + " " + (toBn[split.groupValues[2]] ?: split.groupValues[2])
            lower.all { it.isDigit() || it == '.' } -> bnDigits(lower)
            else -> toBn[lower] ?: word
        }
    }

    /** Bengali name to English, word by word, in title case. */
    fun toEnglish(text: String): String = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { word ->
        val ascii = enDigits(word)
        val en = toEn[word] ?: toEn[ascii] ?: ascii
        when {
            en.lowercase() in acronyms -> en.uppercase()
            en.lowercase() in smallUnits -> en.lowercase()
            isBengali(en) -> en
            else -> brands[en.lowercase()]?.substringBefore(' ') ?: en.replaceFirstChar { it.uppercase() }
        }
    }

    /** English words of a name, whichever language it is in. */
    fun englishWords(name: String): List<String> =
        (if (isBengali(name)) toEnglish(name) else name).lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    fun unitFor(name: String): Pair<String, String>? = englishWords(name).firstNotNullOfOrNull { units[it] }

    fun brandIn(name: String): String? = englishWords(name).firstNotNullOfOrNull { brands[it] }

    private fun bnDigits(text: String) = text.map { if (it in '0'..'9') '০' + (it - '0') else it }.joinToString("")
    private fun enDigits(text: String) = text.map { if (it in '০'..'৯') '0' + (it - '০') else it }.joinToString("")
}

/** What the app can fill in from a product's name. Null means nothing to suggest. */
data class SmartGuess(
    val nameBn: String? = null,
    val nameEn: String? = null,
    val categoryId: String? = null,
    val unitBn: String? = null,
    val unitEn: String? = null,
    val brand: String? = null,
    /** The existing product the category and unit were taken from. */
    val likeProductId: String? = null,
) {
    val isEmpty: Boolean get() = listOf(nameBn, nameEn, categoryId, unitBn, unitEn, brand).all { it.isNullOrBlank() }
}

object SmartFill {
    /**
     * From the name typed in one language: the other language's name, and the category, unit
     * and brand of the most similar product already in the shop. Fields already filled are
     * left alone, so a suggestion never overwrites what someone typed.
     */
    fun guess(
        nameBn: String,
        nameEn: String,
        current: Fill,
        products: List<Product>,
    ): SmartGuess {
        val typed = nameEn.ifBlank { nameBn }.trim()
        if (typed.length < 2) return SmartGuess()
        val otherBn = if (nameBn.isBlank() && nameEn.isNotBlank()) HardwareWords.toBengali(nameEn).takeIf { it != nameEn.trim() } else null
        val otherEn = if (nameEn.isBlank() && nameBn.isNotBlank()) HardwareWords.toEnglish(nameBn).takeIf { it != nameBn.trim() } else null
        val like = mostSimilar(listOf(nameBn, nameEn, otherBn.orEmpty(), otherEn.orEmpty()).filter { it.isNotBlank() }, products)
        val keywordUnit = HardwareWords.unitFor(typed)
        val unitBn = like?.unit?.bn?.takeIf { it.isNotBlank() } ?: keywordUnit?.first
        val unitEn = like?.unit?.en?.takeIf { it.isNotBlank() } ?: keywordUnit?.second
        return SmartGuess(
            nameBn = otherBn,
            nameEn = otherEn,
            categoryId = like?.categoryId?.takeIf { current.categoryId.isBlank() },
            unitBn = unitBn?.takeIf { current.unitBn.isBlank() },
            unitEn = unitEn?.takeIf { current.unitEn.isBlank() },
            brand = HardwareWords.brandIn(typed)?.takeIf { current.brand.isBlank() },
            likeProductId = like?.id,
        )
    }

    /** The fields that a guess may fill, as they stand now. */
    data class Fill(val categoryId: String = "", val unitBn: String = "", val unitEn: String = "", val brand: String = "")

    /** The product sharing the most words with [names] (not counting sizes or brands), or null. */
    fun mostSimilar(names: List<String>, products: List<Product>): Product? {
        val words = names.flatMap { SearchMatcher.tokens(it) }
            .filter { w -> w.length >= 3 && w.none { it.isDigit() } && HardwareWords.brands[w] == null }
            .distinct()
        if (words.isEmpty()) return null
        return products
            .map { p ->
                val hay = listOf(p.name.bn, p.name.en)
                p to words.count { SearchMatcher.score(it, hay) > 0 }
            }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<Product, Int>> { it.second }.thenByDescending { it.first.sortOrder })
            ?.first
    }
}

/** One product typed as a line in "add many at once". */
data class BulkLine(val name: String, val price: Double?)

object BulkLines {
    private val price = Regex("^(?:₹|rs\\.?|rs)?\\s*(\\d{1,7}(?:\\.\\d{1,2})?)\\s*(?:/-|₹|rs)?$", RegexOption.IGNORE_CASE)

    /**
     * One product per line. A number at the end, after a space or a dash, is its price
     * ("Ultratech cement 50kg 380" or "PVC pipe 1 inch - ₹120"); sizes inside the name stay.
     */
    fun parse(text: String): List<BulkLine> = text.lines().mapNotNull { raw ->
        val line = raw.trim().trimStart('-', '•', '*').trim()
        if (line.isEmpty()) return@mapNotNull null
        val parts = line.split(Regex("\\s+-\\s+|\\s+"))
        val last = parts.last()
        val priceMatch = if (parts.size >= 2) price.matchEntire(last) else null
        if (priceMatch != null) {
            val name = line.removeSuffix(last).trim().trimEnd('-', ':').trim()
            BulkLine(name, priceMatch.groupValues[1].toDouble()).takeIf { name.isNotEmpty() }
        } else {
            BulkLine(line, null)
        }
    }.take(MAX_LINES)

    const val MAX_LINES = 50
}

/** One line read from a photo of a supplier's bill, matched to a product when one fits. */
data class BillRead(val raw: String, val item: InventoryItem?, val qty: Double?, val cost: Double?)

object BillReader {
    private val number = Regex("\\d+(?:[.,]\\d+)?")

    /**
     * Reads the printed lines of a supplier bill. A line counts when it has words and numbers;
     * the numbers are read as quantity, rate and amount (amount is checked against
     * quantity × rate when all three are there). The words are matched to the shop's products.
     */
    fun read(text: String, items: List<InventoryItem>): List<BillRead> = text.lines().mapNotNull { raw ->
        val line = raw.trim()
        val words = line.replace(number, " ").replace(Regex("[^\\p{L}\\p{M}\\s]"), " ").trim().replace(Regex("\\s+"), " ")
        if (words.length < 3) return@mapNotNull null
        val nums = number.findAll(line).map { it.value.replace(",", "").toDouble() }.toList()
        if (nums.isEmpty()) return@mapNotNull null
        val (qty, cost) = qtyAndCost(nums)
        BillRead(line, bestMatch(words, items), qty, cost)
    }

    private fun qtyAndCost(nums: List<Double>): Pair<Double?, Double?> {
        // Look for qty × rate = amount among the last three numbers first.
        if (nums.size >= 3) {
            val (a, b, c) = nums.takeLast(3)
            if (a > 0 && b > 0 && kotlin.math.abs(a * b - c) <= maxOf(1.0, c * 0.01)) return a to b
        }
        return when (nums.size) {
            1 -> null to null
            else -> nums[nums.size - 2] to nums.last()
        }
    }

    private fun bestMatch(words: String, items: List<InventoryItem>): InventoryItem? =
        items.map { it to SearchMatcher.score(words, listOf(it.name.bn, it.name.en, it.brand.orEmpty())) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }?.first
            ?: items.map { item ->
                val hay = listOf(item.name.bn, item.name.en)
                item to SearchMatcher.tokens(words).count { w -> w.length >= 3 && SearchMatcher.score(w, hay) > 0 }
            }.filter { it.second >= 2 }.maxByOrNull { it.second }?.first
}
