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
        // Strict UPI-only allowlist: zero SMS inbox noise, zero promo/statement dumps
        private val ALLOWED_UPI_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                        // PhonePe
            "net.one97.paytm",                        // Paytm
            "in.org.npci.upiapp",                     // BHIM
            "com.dreamplug.androidapp",               // CRED
            "in.amazon.mShop.android.shopping",       // Amazon Pay
            "money.super.payments",                   // Super.money
            "com.naviapp",                            // Navi UPI
            "money.jupiter",                          // Jupiter
            "com.epifi.paisa",                        // Fi Money
            "com.sbi.upi",                            // BHIM SBI Pay
            "com.hdfcbank.payzapp",                   // PayZapp
            "com.whatsapp"                            // WhatsApp Pay (filtered strictly by payment keywords)
        )

        fun isAllowedUpiPackage(pkg: String): Boolean {
            return pkg.lowercase(Locale.ROOT) in ALLOWED_UPI_PACKAGES
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        // Drop everything except trusted UPI apps immediately
        if (!isAllowedUpiPackage(pkg)) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = bigText.ifBlank { text }

        if (title.isBlank() && body.isBlank()) return

        // For WhatsApp, require explicit UPI / payment confirmation phrasing so normal chats are ignored
        if (pkg == "com.whatsapp") {
            val lower = "$title $body".lowercase(Locale.ROOT)
            if (!lower.contains("upi") && !lower.contains("paid you") && !lower.contains("you paid")) return
        }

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
        return when (pkg.lowercase(Locale.ROOT)) {
            "com.google.android.apps.nbu.paisa.user" -> "GPay"
            "com.phonepe.app" -> "PhonePe"
            "net.one97.paytm" -> "Paytm"
            "in.org.npci.upiapp" -> "BHIM"
            "com.dreamplug.androidapp" -> "CRED"
            "in.amazon.mShop.android.shopping" -> "Amazon Pay"
            "money.super.payments" -> "Super.money"
            "com.naviapp" -> "Navi"
            "money.jupiter" -> "Jupiter"
            "com.epifi.paisa" -> "Fi Money"
            "com.sbi.upi" -> "BHIM SBI"
            "com.hdfcbank.payzapp" -> "PayZapp"
            "com.whatsapp" -> "WhatsApp Pay"
            else -> "UPI"
        }
    }
}
