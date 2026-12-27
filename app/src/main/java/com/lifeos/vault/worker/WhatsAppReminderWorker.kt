package com.lifeos.vault.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lifeos.vault.R
import com.lifeos.vault.data.local.AppDatabase
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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

        val summaryMsg = buildLiveLedgerReport(appContext, freq, timeLabel)
        fireWhatsAppNotification(appContext, rawNum, digits, freq, timeLabel, summaryMsg)
        return Result.success()
    }

    companion object {
        suspend fun buildLiveLedgerReport(context: Context, freq: String, timeLabel: String): String {
            val entries = runCatching {
                AppDatabase.getInstance(context).ledgerDao().getAllEntries().firstOrNull().orEmpty()
            }.getOrDefault(emptyList())

            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfToday = cal.timeInMillis
            val todayEntries = entries.filter { it.timestamp >= startOfToday }

            val totalExpense = todayEntries.filter { !it.isIncome }.sumOf { it.amount }
            val totalIncome = todayEntries.filter { it.isIncome }.sumOf { it.amount }
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())

            val recentLines = todayEntries.take(5).joinToString("\n") { e ->
                val sign = if (e.isIncome) "+" else "-"
                "• ${e.title}: ${sign}₹${e.amount.toInt()} [${e.category}]"
            }.ifBlank { "• No entries logged today yet." }

            return buildString {
                appendLine("*Wallet Ledger • $freq Report ($dateStr • $timeLabel)*")
                appendLine("Today Expense: ₹${totalExpense.toInt()} | Income: ₹${totalIncome.toInt()}")
                appendLine("Total Vault Entries: ${entries.size}")
                appendLine("")
                appendLine("*Recent Activity:*")
                appendLine(recentLines)
            }.trim()
        }

        fun fireWhatsAppNotification(
            context: Context,
            rawNum: String,
            digits: String,
            freq: String,
            timeLabel: String,
            summaryMsg: String
        ) {
            val encoded = Uri.encode(summaryMsg)
            val waUrl = if (digits.isNotEmpty()) "https://wa.me/$digits?text=$encoded" else "https://wa.me/?text=$encoded"
            val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                9021,
                waIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val channelId = "wallet_ledger_wa_exact_v2"
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    channelId,
                    "Scheduled WhatsApp Ledger Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Exact-time alerts with 1-tap WhatsApp summary"
                    enableVibration(true)
                }
                nm.createNotificationChannel(ch)
            }

            val notif = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("$freq Ledger Summary Ready ($timeLabel)")
                .setContentText("Tap to open WhatsApp with your report ready for $rawNum")
                .setStyle(NotificationCompat.BigTextStyle().bigText(summaryMsg))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(android.R.drawable.ic_menu_send, "Send on WhatsApp", pendingIntent)
                .build()

            nm.notify(9021, notif)
        }
    }
}
