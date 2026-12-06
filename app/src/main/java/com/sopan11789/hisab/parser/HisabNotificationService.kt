package com.sopan11789.hisab.parser

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.sopan11789.hisab.data.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HisabNotificationService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val IGNORED_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "com.instagram.android",
        "com.facebook.orca",
        "com.snapchat.android",
        "com.discord",
        "com.sopan11789.hisab"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg in IGNORED_PACKAGES) return
        if (sbn.isOngoing) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = bigText ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val parsed = TransactionParser.parse(title, text, sbn.postTime) ?: return
        val appLabel = mapPackageToLabel(pkg)

        serviceScope.launch {
            val dao = HisabDatabase.getInstance(applicationContext).hisabDao()
            val tx = TransactionEntity(
                amount = parsed.amount,
                merchant = parsed.merchant,
                normalizedKey = parsed.normalizedKey,
                type = parsed.type,
                category = parsed.category,
                sourceApp = appLabel,
                rawSnippet = "$title: $text".take(160),
                timestamp = sbn.postTime,
                dedupHash = parsed.dedupHash,
                isSubscription = parsed.isKnownSubscription
            )
            val insertedId = dao.insertTransactionIgnoreDuplicate(tx)

            if (insertedId != -1L && parsed.type == TxType.DEBIT) {
                val priorCount = dao.countMatchingMerchantDebits(
                    merchant = parsed.normalizedKey,
                    minAmt = parsed.amount * 0.90,
                    maxAmt = parsed.amount * 1.10
                )
                if (parsed.isKnownSubscription || priorCount >= 2) {
                    val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000
                    dao.upsertSubscription(
                        SubscriptionEntity(
                            normalizedMerchant = parsed.normalizedKey,
                            displayName = parsed.merchant,
                            amount = parsed.amount,
                            lastChargedAt = sbn.postTime,
                            nextExpectedAt = sbn.postTime + thirtyDaysMs
                        )
                    )
                }
            }
        }
    }

    private fun mapPackageToLabel(pkg: String): String = when {
        pkg.contains("nbu.paisa") -> "GPay"
        pkg.contains("phonepe") -> "PhonePe"
        pkg.contains("paytm") -> "Paytm"
        pkg.contains("npci") -> "BHIM"
        pkg.contains("amazon") -> "Amazon Pay"
        pkg.contains("dreamplug") -> "CRED"
        pkg.contains("hdfc") -> "HDFC"
        pkg.contains("icici") -> "ICICI"
        pkg.contains("sbi") -> "SBI"
        pkg.contains("axis") -> "Axis"
        pkg.contains("kotak") -> "Kotak"
        pkg.contains("mms") || pkg.contains("messaging") -> "Bank SMS"
        else -> "UPI / Bank"
    }
}
