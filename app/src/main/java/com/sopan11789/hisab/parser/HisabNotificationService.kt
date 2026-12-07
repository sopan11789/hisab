package com.sopan11789.hisab.parser

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.sopan11789.hisab.data.HisabDatabase
import com.sopan11789.hisab.data.SubscriptionEntity
import com.sopan11789.hisab.data.TransactionEntity
import com.sopan11789.hisab.data.TxType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

class HisabNotificationService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        // Strict allowlist: ONLY SMS, UPI, Banking, and payment-relevant apps are inspected.
        // Apps like Adobe, DigiLocker, Docs, WhatsApp, etc. are ignored immediately.
        private val ALLOWED_PACKAGE_EXACT = setOf(
            // SMS / Messages apps
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.vivo.message",
            "com.samsung.android.messaging",
            // UPI & Payment apps
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                        // PhonePe
            "net.one97.paytm",                        // Paytm
            "in.org.npci.upiapp",                     // BHIM
            "com.dreamplug.androidapp",               // CRED
            "in.amazon.mShop.android.shopping",       // Amazon / Amazon Pay
            "money.super.payments",                   // Super.money
            "com.naviapp",                            // Navi
            "money.jupiter",                          // Jupiter
            "com.epifi.paisa",                        // Fi Money
            "com.csam.icici.bank.imobile",            // iMobile Pay
            "com.sbi.lotusintouch",                   // YONO SBI
            "com.sbi.upi",                            // BHIM SBI Pay
            "com.snapwork.hdfc",                      // HDFC Bank
            "com.hdfcbank.payzapp",                   // PayZapp
            "com.axis.mobile",                        // Axis Mobile
            "com.msf.kbank.mobile",                   // Kotak811 / Mobile Banking
            "com.fss.pnbpsp",                         // PNB One
            "com.canarabank.mobility",                // Canara ai1
            "com.bob.bobworld",                       // bob World
            "com.idfcfirstbank.optimus",              // IDFC FIRST
            // Delivery & Commerce apps (optional order/payment receipts)
            "com.grofers.customerapp",                // Blinkit
            "in.swiggy.android",                      // Swiggy
            "com.application.zomato",                 // Zomato
            "com.zeptoconsumerapp",                   // Zepto
            "com.flipkart.android"                    // Flipkart
        )

        private val ALLOWED_PACKAGE_KEYWORDS = listOf(
            "upi", "paisa", "paytm", "phonepe", "bhim", "bank", "hdfc", "icici", "sbi", "axis", "kotak"
        )

        fun isAllowedPackage(pkg: String): Boolean {
            val lower = pkg.lowercase(Locale.ROOT)
            if (lower in ALLOWED_PACKAGE_EXACT) return true
            // Never allow Adobe, DigiLocker, Docs, Office, or social/media apps even if keyword-adjacent
            val blocked = listOf("adobe", "digilocker", "docs", "drive", "whatsapp", "instagram", "facebook", "youtube", "gmail")
            if (blocked.any { lower.contains(it) }) return false
            return ALLOWED_PACKAGE_KEYWORDS.any { lower.contains(it) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        // Drop non-finance notifications immediately before reading extras
        if (!isAllowedPackage(pkg)) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = bigText.ifBlank { text }

        if (title.isBlank() && body.isBlank()) return

        val parsed = TransactionParser.parse(title, body, sbn.postTime) ?: return
        val sourceLabel = resolveAppLabel(pkg)

        scope.launch {
            val dao = HisabDatabase.getInstance(applicationContext).hisabDao()
            val tx = TransactionEntity(
                amount = parsed.amount,
                merchant = parsed.merchant,
                normalizedKey = parsed.normalizedKey,
                type = parsed.type,
                category = parsed.category,
                sourceApp = sourceLabel,
                rawSnippet = "$title: $body".take(180),
                timestamp = sbn.postTime,
                dedupHash = parsed.dedupHash,
                isSubscription = parsed.isKnownSubscription
            )
            val insertedId = dao.insertTransactionIgnoreDuplicate(tx)

            if (insertedId != -1L && parsed.type == TxType.DEBIT) {
                val priorMatches = dao.countMatchingMerchantDebits(
                    merchant = parsed.normalizedKey,
                    minAmt = parsed.amount * 0.90,
                    maxAmt = parsed.amount * 1.10
                )
                if (parsed.isKnownSubscription || priorMatches >= 2) {
                    dao.upsertSubscription(
                        SubscriptionEntity(
                            normalizedMerchant = parsed.normalizedKey,
                            displayName = parsed.merchant,
                            amount = parsed.amount,
                            lastChargedAt = sbn.postTime,
                            nextExpectedAt = sbn.postTime + TimeUnit.DAYS.toMillis(30),
                            isActive = true
                        )
                    )
                }
            }
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        val lower = pkg.lowercase(Locale.ROOT)
        return when {
            lower.contains("paisa") -> "GPay"
            lower.contains("phonepe") -> "PhonePe"
            lower.contains("paytm") -> "Paytm"
            lower.contains("upiapp") -> "BHIM"
            lower.contains("dreamplug") -> "CRED"
            lower.contains("amazon") -> "Amazon"
            lower.contains("grofers") -> "Blinkit"
            lower.contains("swiggy") -> "Swiggy"
            lower.contains("zomato") -> "Zomato"
            lower.contains("zepto") -> "Zepto"
            lower.contains("flipkart") -> "Flipkart"
            lower.contains("messaging") || lower.contains("mms") || lower.contains("message") -> "SMS Alert"
            else -> "UPI / Bank"
        }
    }
}
