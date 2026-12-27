package com.lifeos.vault.service

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lifeos.vault.data.db.AppDatabase
import com.lifeos.vault.data.db.RecordEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

data class ParsedBankMessage(
    val isFinancial: Boolean,
    val direction: String, // DEBIT or CREDIT
    val amount: Double,
    val merchantOrParty: String,
    val paymentMode: String,
    val upiRefId: String,
    val summary: String
)

object SmsUpiParserEngine {
    private val sensitiveBlockKeywords = listOf(
        "otp", "one time password", "one-time password", "cvv", "pin ", "mpin", "verification code", "do not share"
    )

    private val bankHints = listOf(
        "debited", "credited", "upi", "a/c", "acct", "account", "spent", "paid", "received", "neft", "imps", "pos", "vpa", "inr", "rs.", "rs ", "₹"
    )

    fun isListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val cn = ComponentName(context, NotificationGatekeeperService::class.java)
        return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString())
    }

    fun parseMessage(rawTitle: String, rawBody: String): ParsedBankMessage {
        val combined = "$rawTitle $rawBody".trim()
        val lower = combined.lowercase(Locale.ROOT)

        // Immediate 1ms RAM discard for any OTP/PIN/CVV message — never persisted
        if (combined.isBlank() || sensitiveBlockKeywords.any { lower.contains(it) }) {
            return ParsedBankMessage(false, "NONE", 0.0, "", "UPI", "", "Ignored (OTP/Security or Empty)")
        }

        val hasBankHint = bankHints.any { lower.contains(it) }
        val amtRegex = Regex("(?:rs[.]?|inr|₹)[ ]*([0-9]+(?:,[0-9]{3})*(?:[.][0-9]{1,2})?)", RegexOption.IGNORE_CASE)
        val fallbackAmtRegex = Regex("(?:debited|credited|paid|spent|received)[a-z ]*([0-9]+(?:,[0-9]{3})*(?:[.][0-9]{1,2})?)", RegexOption.IGNORE_CASE)

        val amount = amtRegex.find(combined)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
            ?: fallbackAmtRegex.find(combined)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
            ?: 0.0

        if (!hasBankHint || amount <= 0.0) {
            return ParsedBankMessage(false, "NONE", 0.0, "", "UPI", "", "Not a financial alert")
        }

        val isCredit = lower.contains("credited") || lower.contains("received") || lower.contains("refund") || lower.contains("cashback")
        val direction = if (isCredit) "CREDIT" else "DEBIT"

        val paymentMode = when {
            lower.contains("upi") || lower.contains("@") -> "UPI"
            lower.contains("card") || lower.contains("pos") -> "CARD"
            lower.contains("neft") || lower.contains("imps") || lower.contains("rtgs") || lower.contains("a/c") -> "BANK"
            else -> "UPI"
        }

        val refRegex = Regex("(?:ref(?:erence)?(?:[ ]*no[.]?)?|utr|upi[ ]*id)[: #-]*([A-Za-z0-9]{6,22})", RegexOption.IGNORE_CASE)
        val upiRef = refRegex.find(combined)?.groupValues?.get(1).orEmpty()

        val partyRegex = Regex("(?:to|from|at|merchant|vpa)[ ]+([A-Za-z0-9@._ -]{2,32})", RegexOption.IGNORE_CASE)
        val party = partyRegex.find(combined)?.groupValues?.get(1)?.trim()
            ?: rawTitle.takeIf { it.isNotBlank() }
            ?: "Bank / UPI Alert"

        val summary = "$direction • ₹${amount.toInt()} • $party ($paymentMode)" + if (upiRef.isNotBlank()) " • Ref: $upiRef" else ""
        return ParsedBankMessage(true, direction, amount, party, paymentMode, upiRef, summary)
    }

    fun toRecordEntity(parsed: ParsedBankMessage, rawSnippet: String): RecordEntity {
        val isCredit = parsed.direction == "CREDIT"
        val meta = JSONObject().apply {
            put("source", "NOTIFICATION")
            put("direction", parsed.direction)
            if (parsed.upiRefId.isNotBlank()) put("upiRefId", parsed.upiRefId)
            put("snippet", rawSnippet.take(140))
        }.toString()

        return RecordEntity(
            moduleType = if (isCredit) "INCOME" else "EXPENSE",
            title = if (isCredit) "Received from ${parsed.merchantOrParty}" else "Paid to ${parsed.merchantOrParty}",
            merchantOrPerson = parsed.merchantOrParty,
            amount = parsed.amount,
            paymentMode = parsed.paymentMode,
            status = "SETTLED",
            metadataJson = meta
        )
    }
}

class NotificationGatekeeperService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == packageName) return

        val prefs = getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("sms_auto_parser_on", true)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()

        val parsed = SmsUpiParserEngine.parseMessage(title, text)
        if (!parsed.isFinancial) return

        // Deduplicate identical alerts within 30 seconds
        val fingerprint = "${parsed.direction}_${parsed.amount}_${parsed.upiRefId}_${parsed.merchantOrParty}"
        val lastFp = prefs.getString("last_notif_fp", "")
        val lastTs = prefs.getLong("last_notif_ts", 0L)
        val now = System.currentTimeMillis()
        if (fingerprint == lastFp && (now - lastTs) < 30_000L) return

        prefs.edit().putString("last_notif_fp", fingerprint).putLong("last_notif_ts", now).apply()

        serviceScope.launch {
            runCatching {
                val dao = AppDatabase.create(applicationContext).lifeOsDao()
                dao.insertRecord(SmsUpiParserEngine.toRecordEntity(parsed, "$title: $text"))
            }
        }
    }
}
