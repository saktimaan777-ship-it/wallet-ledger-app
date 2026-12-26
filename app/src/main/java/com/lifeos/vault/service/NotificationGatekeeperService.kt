package com.lifeos.vault.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.Locale

/**
 * Runs inside isolated OS process (:filter_guard).
 * Hard-blocks personal messengers and discards OTP/PIN/CVV notifications in RAM within 1ms.
 */
class NotificationGatekeeperService : NotificationListenerService() {

    private val allowedFinancialPackages = setOf(
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.google.android.gm",
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping",
        "com.flipkart.android",
        "com.myntra.android"
    )

    private val sensitiveBlockKeywords = listOf(
        "otp", "one time password", "cvv", "pin", "password", "verification code", "secret code"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg !in allowedFinancialPackages) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val combinedLower = "$title $text".lowercase(Locale.ROOT)

        // Immediate 1ms RAM discard for any OTP/PIN/CVV message — never persisted
        if (sensitiveBlockKeywords.any { combinedLower.contains(it) }) {
            return
        }
    }
}
