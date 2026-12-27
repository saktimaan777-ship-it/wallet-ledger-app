package com.lifeos.vault.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.lifeos.vault.R
import com.lifeos.vault.data.db.AppDatabase
import com.lifeos.vault.data.db.RecordEntity
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object LedgerAutomationScheduler {
    const val WA_WORK_NAME = "lifeos_whatsapp_periodic_report"
    const val SALARY_WORK_NAME = "lifeos_auto_salary_monthly"

    fun computeInitialDelayMillis(hourOfDay: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }

    fun scheduleWhatsAppReport(context: Context, enabled: Boolean, hourOfDay: Int, minute: Int, freq: String) {
        val wm = WorkManager.getInstance(context)
        val prefs = context.getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE)
        if (!enabled) {
            wm.cancelUniqueWork(WA_WORK_NAME)
            prefs.edit().putString("wa_next_run", "Paused (Scheduler OFF)").apply()
            return
        }
        val repeatHours = when (freq) {
            "Weekly" -> 24L * 7L
            "Monthly" -> 24L * 30L
            else -> 24L
        }
        val delayMs = computeInitialDelayMillis(hourOfDay, minute)
        val nextCal = Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() + delayMs }
        val nextFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(nextCal.time)
        prefs.edit().putString("wa_next_run", nextFmt).apply()

        val req = PeriodicWorkRequestBuilder<WhatsAppReminderWorker>(repeatHours, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(WA_WORK_NAME)
            .build()

        wm.enqueueUniquePeriodicWork(WA_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun triggerTestReportNow(context: Context) {
        val req = OneTimeWorkRequestBuilder<WhatsAppReminderWorker>()
            .setInputData(workDataOf("is_test" to true))
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }

    fun scheduleAutoSalary(context: Context, enabled: Boolean, creditDay: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(SALARY_WORK_NAME)
            return
        }
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, creditDay.coerceIn(1, 28))
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (!after(now)) {
                add(Calendar.MONTH, 1)
            }
        }
        val delayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val req = PeriodicWorkRequestBuilder<AutoSalaryWorker>(30L, TimeUnit.DAYS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(SALARY_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

class WhatsAppReminderWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = appContext.getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE)
        val isTest = inputData.getBoolean("is_test", false)
        if (!isTest && !prefs.getBoolean("daily_summary_on", true)) return Result.success()

        val rawNum = prefs.getString("wa_number", "+917827468019").orEmpty()
        val digits = rawNum.filter { it.isDigit() }
        val freq = prefs.getString("wa_freq", "Daily").orEmpty()
        val timeLabel = prefs.getString("wa_time_label", "09:00 PM").orEmpty()
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())

        val records = runCatching {
            AppDatabase.create(appContext).lifeOsDao().observeRecentRecords(200).first()
        }.getOrDefault(emptyList())

        val totalSpend = records.filter { it.moduleType != "INCOME" }.sumOf { it.amount }.toInt()
        val totalIncome = records.filter { it.moduleType == "INCOME" }.sumOf { it.amount }.toInt()
        val pendingUdhar = records.filter { it.status == "PENDING_UDHAR" }.sumOf { it.amount }.toInt()
        val pendingRefund = records.filter { it.status == "PENDING_REFUND" }.sumOf { it.amount }.toInt()

        val summaryMsg = buildString {
            appendLine("*Wallet Ledger • $freq Report ($dateStr • $timeLabel)*")
            appendLine("• Total Spend: ₹$totalSpend")
            appendLine("• Total Income: ₹$totalIncome")
            appendLine("• Pending Udhar: ₹$pendingUdhar")
            appendLine("• Pending Refunds: ₹$pendingRefund")
            append("• Total Entries: ${records.size}")
        }

        val deliveredAt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        prefs.edit()
            .putString("wa_last_status", "Dispatched notification at $deliveredAt")
            .apply()

        fireWhatsAppNotification(appContext, rawNum, digits, freq, timeLabel, summaryMsg)
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "lifeos_wa_reports"

        fun fireWhatsAppNotification(
            context: Context,
            rawNum: String,
            digits: String,
            freq: String,
            timeLabel: String,
            summaryMsg: String
        ) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "WhatsApp Ledger Reports", NotificationManager.IMPORTANCE_HIGH)
                )
            }

            // Direct WhatsApp ACTION_SEND intent with system share-sheet fallback
            val pm = context.packageManager
            val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            }

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, summaryMsg)
                if (waPkg != null) {
                    setPackage(waPkg)
                    if (digits.isNotEmpty()) {
                        putExtra("jid", "$digits@s.whatsapp.net")
                    }
                }
            }
            val chooserIntent = Intent.createChooser(sendIntent, "Send Wallet Ledger Report on WhatsApp").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val pi = PendingIntent.getActivity(
                context,
                8812,
                chooserIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Wallet Ledger • $freq Report Ready")
                .setContentText("Tap 'Send on WhatsApp' to dispatch your summary ($timeLabel)")
                .setStyle(NotificationCompat.BigTextStyle().bigText(summaryMsg))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .addAction(android.R.drawable.ic_menu_send, "Send on WhatsApp", pi)
                .setAutoCancel(true)
                .build()

            nm.notify(8812, notif)
        }
    }
}

class AutoSalaryWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = appContext.getSharedPreferences("lifeos_income_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_credit_on", false)) return Result.success()

        val amount = prefs.getString("monthly_income", "0")?.toDoubleOrNull() ?: 0.0
        val account = prefs.getString("target_account", "Primary Bank") ?: "Primary Bank"
        if (amount <= 0.0) return Result.success()

        val ym = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
        if (prefs.getString("last_salary_ym", "") == ym) return Result.success()

        val meta = JSONObject().apply {
            put("source", "AUTO_SALARY")
            put("account", account)
        }.toString()

        runCatching {
            AppDatabase.create(appContext).lifeOsDao().insertRecord(
                RecordEntity(
                    moduleType = "INCOME",
                    title = "Monthly Auto-Salary ($account)",
                    merchantOrPerson = account,
                    amount = amount,
                    paymentMode = "BANK",
                    status = "SETTLED",
                    metadataJson = meta
                )
            )
            prefs.edit().putString("last_salary_ym", ym).apply()
        }
        return Result.success()
    }
}
