package com.sopan11789.hisab.parser

import com.sopan11789.hisab.data.TxCategory
import com.sopan11789.hisab.data.TxType
import java.security.MessageDigest
import java.util.Locale

data class ParsedTransaction(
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
        "otp", "one time password", "verification code", "do not share",
        "statement", "total due", "minimum due", "min due", "bill generated",
        "available limit", "credit limit", "avail bal", "avbl bal", "available balance",
        "clear bal", "ledger bal", "pre-approved", "loan offer", "win ", "reward points",
        "cashback offer", "voucher", "click here", "unsubscribe", "kyc", "expire",
        "failed", "declined", "unsuccessful", "not completed", "insufficient",
        "request from", "requested", "collect request", "has requested", "due on"
    )

    private val ACCOUNT_OR_UPI_MARKERS = listOf(
        "a/c", "acct", "account", "upi", "vpa", "imps", "neft", "rtgs",
        "card", "xx", "debited", "spent", "paid to", "sent to", "trf to", "transfer to",
        "autopay", "mandate", "withdrawn"
    )

    private val DEBIT_KEYWORDS = listOf(
        "paid", "debited", "sent", "spent", "purchase", "withdrawn", "dr ", "autopay", "trf to"
    )

    private val CREDIT_KEYWORDS = listOf(
        "credited", "received", "refund", "reversed", "cashback", "deposited", "cr "
    )

    private val SELF_TRANSFER_KEYWORDS = listOf(
        "self transfer", "own account", "linked account", "transfer to self"
    )

    private val AMOUNT_REGEX = Regex(
        """(?:rs\.?|inr|₹)\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(title: String, body: String, timestampMs: Long = System.currentTimeMillis()): ParsedTransaction? {
        val combined = "$title $body".trim()
        if (combined.length < 12) return null

        val lower = combined.lowercase(Locale.ROOT)

        // 1. Block OTPs, promos, statements, failed txns, and balance alerts
        if (IGNORE_KEYWORDS.any { lower.contains(it) }) return null

        // 2. Require a real bank/UPI/card marker so random SMS with "Rs." are ignored
        if (ACCOUNT_OR_UPI_MARKERS.none { lower.contains(it) }) return null

        // 3. Extract transaction amount (ignore absurdly large promo/limit numbers > 10 Lakh)
        val match = AMOUNT_REGEX.find(combined) ?: return null
        val rawAmt = match.groupValues[1].replace(",", "")
        val amount = rawAmt.toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount > 1000000.0) return null

        // 4. Determine transaction direction
        val isSelf = SELF_TRANSFER_KEYWORDS.any { lower.contains(it) }
        val isDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val isCredit = CREDIT_KEYWORDS.any { lower.contains(it) }

        val type = when {
            isSelf -> TxType.SELF_TRANSFER
            isDebit -> TxType.DEBIT
            isCredit && !isDebit -> TxType.CREDIT
            else -> return null
        }

        // 5. Extract clean merchant / payee name
        val rawMerchant = extractMerchant(title, body)
        val cleanMerchant = sanitizeMerchantName(rawMerchant)
        val normalizedKey = normalizeMerchant(cleanMerchant)
        val category = classifyCategory(normalizedKey, lower)
        val isSub = isKnownSubscriptionMerchant(normalizedKey, lower)

        // Deduplicate by amount + normalized merchant + 10-minute bucket
        val timeBucket = timestampMs / (10 * 60 * 1000L)
        val dedupHash = sha256("${amount}_${normalizedKey}_${type.name}_$timeBucket")

        return ParsedTransaction(
            amount = amount,
            merchant = cleanMerchant,
            normalizedKey = normalizedKey,
            type = type,
            category = category,
            dedupHash = dedupHash,
            isKnownSubscription = isSub
        )
    }

    private fun extractMerchant(title: String, body: String): String {
        val patterns = listOf(
            Regex("""(?:paid to|sent to|to|at|towards|trf to|for)\s+([A-Za-z0-9 &._-]{2,32})""", RegexOption.IGNORE_CASE),
            Regex("""(?:vpa|upi)\s*[:/-]?\s*([A-Za-z0-9._-]+@[A-Za-z]+)""", RegexOption.IGNORE_CASE),
            Regex("""info[:\s-]+([A-Za-z0-9 &._-]{2,32})""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val m = regex.find(body) ?: regex.find(title)
            if (m != null) {
                val candidate = m.groupValues[1].trim()
                if (candidate.isNotBlank()) return candidate
            }
        }
        val cleanTitle = title.replace(Regex("""^[A-Z]{2}-[A-Z0-9]+$"""), "").trim()
        return cleanTitle.ifBlank { "UPI / Bank Debit" }
    }

    private fun sanitizeMerchantName(raw: String): String {
        val stripped = raw
            .replace(Regex("""\b(on|via|upi|ref|no|txn|utr|id|avl|bal|rs|inr|view|http\S*)\b.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[^A-Za-z0-9 @&._-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', '_')

        if (stripped.length < 2 || stripped.equals("view", ignoreCase = true) || stripped.all { it.isDigit() }) {
            return "UPI / Bank Debit"
        }
        return stripped.take(28)
    }

    fun normalizeMerchant(name: String): String {
        return name.lowercase(Locale.ROOT)
            .replace(Regex("""@.*"""), "")
            .replace(Regex("""[^a-z0-9]"""), "")
            .ifBlank { "upidebit" }
    }

    private fun classifyCategory(normalized: String, fullLowerText: String): TxCategory {
        if (listOf(
                "zerodha", "groww", "upstox", "angelone", "kuvera", "coin", "indmoney",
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
                "idfcfirst", "slice", "lazypay", "simpl", "kreditbee", "navi", "kissht"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.EMI

        if (listOf(
                "netflix", "spotify", "prime", "hotstar", "youtube", "apple", "googleplay",
                "sonyliv", "zee5", "jiocinema", "icloud", "chatgpt", "openai"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.SUBSCRIPTION

        if (listOf(
                "swiggy", "zomato", "dominos", "mcdonald", "kfc", "starbucks", "cafe",
                "restaurant", "food", "bakery", "chai", "eatclub", "burger"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.FOOD

        if (listOf(
                "blinkit", "zepto", "instamart", "bigbasket", "dmart", "reliance",
                "grocery", "supermarket", "milk", "kirana", "jiomart"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.GROCERIES

        if (listOf(
                "uber", "ola", "rapido", "metro", "irctc", "redbus", "petrol", "fuel",
                "hpcl", "bpcl", "iocl", "shell", "fastag", "parking"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.TRAVEL

        if (listOf(
                "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "croma", "decathlon"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.SHOPPING

        if (listOf(
                "airtel", "jio", "vi", "bsnl", "electricity", "bescom", "mahavitaran",
                "tata power", "water", "gas", "broadband", "actfibernet", "recharge", "bill"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.BILLS

        if (listOf(
                "pharmacy", "apollo", "medplus", "1mg", "pharmeasy", "hospital", "clinic", "doctor"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.HEALTH

        if (listOf(
                "bookmyshow", "pvr", "inox", "cinema", "movie", "steam", "playstation"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.FUN

        if (listOf(
                "udemy", "coursera", "unacademy", "byjus", "physicswallah", "school", "college", "tuition"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.EDUCATION

        return TxCategory.OTHER
    }

    private fun isKnownSubscriptionMerchant(normalized: String, fullLowerText: String): Boolean {
        return listOf(
            "netflix", "spotify", "prime", "hotstar", "youtube", "icloud",
            "chatgpt", "autopay", "mandate", "sip", "emi"
        ).any { normalized.contains(it) || fullLowerText.contains(it) }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
