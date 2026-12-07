package com.sopan11789.hisab.parser

import com.sopan11789.hisab.data.TxCategory
import com.sopan11789.hisab.data.TxType
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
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
        "request from", "requested", "collect request", "has requested", "due on",
        "will be debited", "to be debited", "scheduled", "upcoming", "reminder",
        "mandate created", "mandate registered", "can be debited", "enable auto"
    )

    private val ACCOUNT_OR_UPI_MARKERS = listOf(
        "a/c", "acct", "account", "upi", "vpa", "imps", "neft", "rtgs",
        "card", "xx", "debited", "credited", "received", "deposited",
        "spent", "paid to", "sent to", "trf to", "transfer to",
        "autopay", "withdrawn", "ach", "refund"
    )

    private val DEBIT_KEYWORDS = listOf(
        "paid", "debited", "sent", "spent", "purchase", "withdrawn", "dr ", "autopay", "trf to", "transfer to", "ach d"
    )

    private val CREDIT_KEYWORDS = listOf(
        "credited", "received", "refund", "reversed", "cashback", "deposited", "cr "
    )

    private val SELF_TRANSFER_KEYWORDS = listOf(
        "self transfer", "own account", "linked account", "transfer to self"
    )

    private val AMOUNT_PATTERNS = listOf(
        Regex("""(?:debited|credited|received|deposited|paid|sent|spent|withdrawn|purchase of|trf|transfer|refund of)\s*(?:by|for|of|with|to|from|rs\.?|inr|₹)?\s*(?:rs\.?|inr|₹)\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(?:rs\.?|inr|₹)\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)\s*(?:has been\s+|is\s+)?(?:debited|credited|received|deposited|paid|sent|spent|withdrawn|transferred|refunded)""", RegexOption.IGNORE_CASE),
        Regex("""(?:a/c|acct|account|card)\s*[x*0-9]*\s*(?:debited|credited|spent)\s*(?:by|for|with)?\s*(?:rs\.?|inr|₹)\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
    )

    fun parse(title: String, body: String, timestampMs: Long = System.currentTimeMillis()): ParsedTransaction? {
        val combined = "$title $body".trim()
        if (combined.length < 12) return null

        val lower = combined.lowercase(Locale.ROOT)

        if (IGNORE_KEYWORDS.any { lower.contains(it) }) return null
        if (ACCOUNT_OR_UPI_MARKERS.none { lower.contains(it) }) return null

        val cleanedBody = combined
            .replace(Regex("""(?:avl|avbl|available|clear|ledger)\s*bal(?:ance)?.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""(?:utr|ref|rrn|txn)\s*(?:no|id|#)?\s*[:.-]?\s*[A-Za-z0-9]+""", RegexOption.IGNORE_CASE), "")

        var amount: Double? = null
        for (regex in AMOUNT_PATTERNS) {
            val match = regex.find(cleanedBody)
            if (match != null) {
                val parsedAmt = match.groupValues[1].replace(",", "").toDoubleOrNull()
                if (parsedAmt != null && parsedAmt > 0.0 && parsedAmt <= 1000000.0) {
                    amount = parsedAmt
                    break
                }
            }
        }
        val finalAmount = amount ?: return null

        val isSelf = SELF_TRANSFER_KEYWORDS.any { lower.contains(it) }
        val isDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val isCredit = CREDIT_KEYWORDS.any { lower.contains(it) }

        val type = when {
            isSelf -> TxType.SELF_TRANSFER
            isDebit && !isCredit -> TxType.DEBIT
            isCredit && !isDebit -> TxType.CREDIT
            // Handle "A/c debited ... and credited to merchant" as DEBIT, vs "credited to your A/c" as CREDIT
            isDebit && isCredit -> {
                if (lower.contains("credited to your") || lower.contains("credited to a/c") || lower.contains("credited to acct")) {
                    TxType.CREDIT
                } else {
                    TxType.DEBIT
                }
            }
            else -> return null
        }

        val rawMerchant = extractMerchant(title, cleanedBody, lower, type)
        val cleanMerchant = sanitizeMerchantName(rawMerchant, lower, type)
        val normalizedKey = normalizeMerchant(cleanMerchant)
        val category = classifyCategory(normalizedKey, lower)
        val isSub = (type == TxType.DEBIT) && isKnownSubscriptionMerchant(normalizedKey, lower)

        val localDate = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        val formattedAmt = String.format(Locale.ROOT, "%.2f", finalAmount)
        val dedupHash = sha256("${formattedAmt}_${type.name}_$localDate")

        return ParsedTransaction(
            amount = finalAmount,
            merchant = cleanMerchant,
            normalizedKey = normalizedKey,
            type = type,
            category = category,
            dedupHash = dedupHash,
            isKnownSubscription = isSub
        )
    }

    private fun extractMerchant(title: String, body: String, lower: String, type: TxType): String {
        val patterns = if (type == TxType.CREDIT) {
            listOf(
                Regex("""(?:from|by|via)\s+([A-Za-z0-9 &._-]{2,32})""", RegexOption.IGNORE_CASE),
                Regex("""info[:\s-]+([A-Za-z0-9 &._-]{2,32})""", RegexOption.IGNORE_CASE)
            )
        } else {
            listOf(
                Regex("""(?:paid to|sent to|to|at|towards|trf to|transfer to|for)\s+([A-Za-z0-9 &._-]{2,32})""", RegexOption.IGNORE_CASE),
                Regex("""(?:vpa|upi)\s*[:/-]?\s*([A-Za-z0-9._-]+@[A-Za-z]+)""", RegexOption.IGNORE_CASE),
                Regex("""info[:\s-]+([A-Za-z0-9 &._-]{2,32})""", RegexOption.IGNORE_CASE)
            )
        }
        for (regex in patterns) {
            val m = regex.find(body) ?: regex.find(title)
            if (m != null) {
                val candidate = m.groupValues[1].trim()
                if (candidate.isNotBlank()) return candidate
            }
        }
        val cleanTitle = title.replace(Regex("""^[A-Z]{2}-[A-Z0-9]+$"""), "").trim()
        return cleanTitle
    }

    private fun sanitizeMerchantName(raw: String, lower: String, type: TxType): String {
        val stripped = raw
            .replace(Regex("""\b(on|via|upi|ref|no|txn|utr|id|avl|bal|rs|inr|view|with|your|a/c|acct|account|http\S*)\b.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[^A-Za-z0-9 @&._-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', '-', '_')

        if (stripped.length < 2 ||
            stripped.equals("view", ignoreCase = true) ||
            stripped.equals("rtgs", ignoreCase = true) ||
            stripped.equals("neft", ignoreCase = true) ||
            stripped.equals("imps", ignoreCase = true) ||
            stripped.all { it.isDigit() }
        ) {
            return when {
                lower.contains("rtgs") -> "RTGS Transfer"
                lower.contains("neft") -> "NEFT Transfer"
                lower.contains("imps") -> "IMPS Transfer"
                type == TxType.CREDIT -> "Account Credit"
                else -> "UPI / Bank Debit"
            }
        }
        return stripped.take(28)
    }

    fun normalizeMerchant(name: String): String {
        return name.lowercase(Locale.ROOT)
            .replace(Regex("""@.*"""), "")
            .replace(Regex("""[^a-z0-9]"""), "")
            .ifBlank { "banktx" }
    }

    private fun classifyCategory(normalized: String, fullLowerText: String): TxCategory {
        if (listOf(
                "zerodha", "groww", "upstox", "angelone", "kuvera", "coin", "indmoney",
                "cams", "kfintech", "nse", "bse", "cdsl", "nsdl", "mutualfund", "sip", "dividend"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.SHARES_MF

        if (listOf(
                "sovereigngold", "sgb", "digitalgold", "safegold", "jarapp", "gullak",
                "ppf", "nps", "smallcase", "fixeddeposit", "recurringdeposit", "investment"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.INVESTMENT

        if (listOf(
                "emi", "loan", "ach", "nach", "bajajfin", "bajajfinance", "homecredit", "tatacapital",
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
                "grocery", "supermarket", "milk", "dairy", "kirana", "jiomart"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.GROCERIES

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
                "udemy", "coursera", "unacademy", "byjus", "physicswallah", "school", "college", "tuition"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.EDUCATION

        if (listOf(
                "neft", "rtgs", "imps", "transfer to", "trf to", "fund transfer",
                "mrs ", "mrs.", "mr ", "mr.", "shri ", "smt ", "kumari ", "bhai", "tai"
            ).any { normalized.contains(it) || fullLowerText.contains(it) }
        ) return TxCategory.TRANSFER

        return TxCategory.OTHER
    }

    private fun isKnownSubscriptionMerchant(normalized: String, fullLowerText: String): Boolean {
        return listOf(
            "netflix", "spotify", "prime", "hotstar", "youtube", "icloud",
            "chatgpt", "autopay", "mandate", "sip", "emi", "ach"
        ).any { normalized.contains(it) || fullLowerText.contains(it) }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
