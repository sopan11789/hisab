package com.sopan11789.hisab.parser

import com.sopan11789.hisab.data.TxCategory
import com.sopan11789.hisab.data.TxType
import java.security.MessageDigest
import java.util.Locale

data class ParsedPayment(
    val amount: Double,
    val merchant: String,
    val normalizedKey: String,
    val type: TxType,
    val category: TxCategory,
    val dedupHash: String,
    val isKnownSubscription: Boolean
)

object TransactionParser {

    private val IGNORE_KEYWORDS = listOf(
        "otp", "one time password", "requested", "collect request",
        "win ", "loan", "pre-approved", "apply now", "offer", "voucher",
        "has requested", "wants to collect", "failed", "declined", "unsuccessful"
    )

    private val SELF_TRANSFER_KEYWORDS = listOf(
        "self transfer", "own account", "credit card bill", "cc bill", "to self"
    )

    private val DEBIT_KEYWORDS = listOf(
        "paid", "debited", "sent", "spent", "purchase", "withdrawn", "dr ", "autopay"
    )
    private val CREDIT_KEYWORDS = listOf(
        "credited", "received", "refund", "reversed", "cashback", "deposited", "cr "
    )

    private val AMOUNT_REGEX = Regex(
        """(?:₹|rs\.?|inr)\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val MERCHANT_REGEX = Regex(
        """(?:paid to|sent to|to|at|towards)\s+([A-Za-z0-9 &._-]{2,32})""",
        RegexOption.IGNORE_CASE
    )

    private val SUBSCRIPTION_MERCHANTS = listOf(
        "netflix", "spotify", "youtube", "amazon prime", "hotstar", "jiohotstar",
        "sony liv", "zee5", "apple", "google one", "icloud", "chatgpt", "openai",
        "swiggy one", "zomato gold", "cult", "gym", "airtel", "jiofiber", "act fibernet"
    )

    fun parse(title: String, body: String, timestamp: Long = System.currentTimeMillis()): ParsedPayment? {
        val fullText = "$title $body".trim()
        val lower = fullText.lowercase(Locale.ROOT)

        if (fullText.isBlank()) return null
        if (IGNORE_KEYWORDS.any { lower.contains(it) }) return null

        val amountMatch = AMOUNT_REGEX.find(fullText) ?: return null
        val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount > 10_00_000.0) return null

        val isSelf = SELF_TRANSFER_KEYWORDS.any { lower.contains(it) }
        val isDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val isCredit = CREDIT_KEYWORDS.any { lower.contains(it) }

        val type = when {
            isSelf -> TxType.SELF_TRANSFER
            isDebit && !isCredit -> TxType.DEBIT
            isCredit && !isDebit -> TxType.CREDIT
            lower.contains("paid") || lower.contains("sent") -> TxType.DEBIT
            else -> return null
        }

        val rawMerchant = extractMerchant(title, body)
        val normalized = normalizeMerchant(rawMerchant)
        val isSub = SUBSCRIPTION_MERCHANTS.any { normalized.contains(it) } || lower.contains("autopay") || lower.contains("mandate")
        val category = inferCategory(normalized, lower, isSub)

        val fiveMinBucket = timestamp / (5 * 60 * 1000L)
        val dedupHash = sha256("${amount.toInt()}_${type.name}_${normalized}_$fiveMinBucket")

        return ParsedPayment(
            amount = amount,
            merchant = rawMerchant,
            normalizedKey = normalized,
            type = type,
            category = category,
            dedupHash = dedupHash,
            isKnownSubscription = isSub || category == TxCategory.EMI
        )
    }

    private fun extractMerchant(title: String, body: String): String {
        val m1 = MERCHANT_REGEX.find(body)?.groupValues?.getOrNull(1)
        val m2 = MERCHANT_REGEX.find(title)?.groupValues?.getOrNull(1)
        val candidate = (m1 ?: m2 ?: title)
            .replace(Regex("""\b(upi|ref|no|txn|id|on|via|using|bank|a/c)\b.*""", RegexOption.IGNORE_CASE), "")
            .trim()
        return candidate.ifBlank { "UPI Payment" }.take(28)
    }

    fun normalizeMerchant(name: String): String {
        return name.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]"""), "")
            .take(20)
            .ifBlank { "upipayment" }
    }

    private fun inferCategory(normalized: String, fullLowerText: String, isSub: Boolean): TxCategory {
        if (listOf(
                "zerodha", "groww", "upstox", "angelone", "angelbroking", "kuvera",
                "coin", "paytmmoney", "indmoney", "icicidirect", "hdfcsec", "kotaksec",
                "motilal", "sbimf", "hdfcmf", "nippon", "axisamc", "paragparikh",
                "cams", "kfintech", "nse", "bse", "cdsl", "nsdl", "mutualfund", "sip"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.SHARES_MF

        if (listOf(
                "sovereigngold", "sgb", "digitalgold", "safegold", "jarapp", "gullak",
                "ppf", "nps", "smallcase", "fixeddeposit", "recurringdeposit", "investment"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.INVESTMENT

        if (listOf(
                "emi", "loan", "bajajfin", "bajajfinance", "homecredit", "tatacapital",
                "idfcfirst", "slice", "lazypay", "simpl", "kreditbee", "navi", "kissht",
                "nach", "ecs"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.EMI

        if (listOf(
                "udemy", "coursera", "unacademy", "physicswallah", "byju", "vedantu",
                "scaler", "upgrad", "simplilearn", "school", "college", "university",
                "tuition", "institute", "academy", "book", "stationery", "exam", "fees"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.EDUCATION

        if (listOf(
                "bookmyshow", "bms", "pvr", "inox", "cinepolis", "district", "paytminsider",
                "gaming", "steam", "playstation", "xbox", "bowling", "arcade", "club",
                "pub", "brewery", "resort", "amusement", "wonderla", "imagica"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.FUN

        if (listOf(
                "blinkit", "zepto", "instamart", "dmart", "bigbasket", "bbdaily",
                "jiomart", "naturebasket", "more", "reliancefresh", "spencer",
                "grocery", "groceries", "kirana", "supermarket", "mart", "dairy",
                "milk", "amul", "countrydelight", "vegetables", "fruits"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.GROCERIES

        if (isSub) return TxCategory.SUBSCRIPTION

        if (listOf(
                "swiggy", "zomato", "eatsure", "magicpin", "chai", "cafe", "coffee",
                "starbucks", "restaurant", "hotel", "bakery", "domino", "pizzahut",
                "kfc", "mcd", "burgerking", "biryani", "sweet", "dhaba", "canteen"
            ).any { normalized.contains(it) }
        ) return TxCategory.FOOD

        if (listOf(
                "uber", "ola", "rapido", "nammayatri", "metro", "irctc", "redbus",
                "makemytrip", "goibibo", "indigo", "airindia", "petrol", "diesel",
                "fuel", "hpcl", "bpcl", "ioc", "shell", "fastag", "parking"
            ).any { normalized.contains(it) }
        ) return TxCategory.TRAVEL

        if (listOf(
                "bescom", "mahavitaran", "adani", "tatapower", "electricity", "water",
                "gas", "igl", "mgl", "broadband", "recharge", "airtel", "jio", "vi", "bsnl"
            ).any { normalized.contains(it) }
        ) return TxCategory.BILLS

        if (listOf(
                "amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "tatacliq",
                "croma", "reliancedigital", "vijaysales", "decathlon", "zudio", "westside"
            ).any { normalized.contains(it) }
        ) return TxCategory.SHOPPING

        if (listOf(
                "apollo", "medplus", "pharmeasy", "1mg", "netmeds", "hospital",
                "clinic", "pharmacy", "chemist", "medical", "diagnostic", "lalpath"
            ).any { normalized.contains(it) }
        ) return TxCategory.HEALTH

        return TxCategory.OTHER
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
