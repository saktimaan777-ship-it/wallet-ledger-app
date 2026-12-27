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

class WhatsAppReminderWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = appContext.getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("daily_summary_on", true)) return Result.success()

        val rawNum = prefs.getString("wa_number", "+917827468019").orEmpty()
        val digits = rawNum.filter { it.isDigit() }
        val freq = prefs.getString("wa_freq", "Daily").orEmpty()
        val timeLabel = prefs.getString("wa_time_label", "09:00 PM").orEmpty()

        val summaryMsg = "Wallet Ledger ($freq Report - $timeLabel):\nTap Send to log your end-of-day ledger summary in Message Yourself."
        val encoded = Uri.encode(summaryMsg)
        val waUrl = if (digits.isNotEmpty()) "https://wa.me/$digits?text=$encoded" else "https://wa.me/?text=$encoded"
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            appContext,
            9021,
            waIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = "wallet_ledger_wa_reminders"
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                channelId,
                "WhatsApp Ledger Summaries",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(ch)
        }

        val notif = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$freq Ledger Summary Ready ($timeLabel)")
            .setContentText("Tap to open WhatsApp & send report to $rawNum")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$freq Ledger Summary Ready ($timeLabel)\nTap to open WhatsApp (Message Yourself) and send your report to $rawNum."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        nm.notify(9021, notif)
        return Result.success()
    }
}
