package com.lifeos.vault.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar

class WhatsAppExactAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("daily_summary_on", true)) return

        // Trigger immediate Worker to read Room DB & post High-Priority Notification
        val req = OneTimeWorkRequestBuilder<WhatsAppReminderWorker>().build()
        WorkManager.getInstance(context).enqueue(req)

        // Reschedule next occurrence automatically
        val h = prefs.getInt("wa_hour", 21)
        val m = prefs.getInt("wa_minute", 0)
        val freq = prefs.getString("wa_freq", "Daily") ?: "Daily"
        scheduleExactAlarm(context, true, h, m, freq)
    }

    companion object {
        fun scheduleExactAlarm(context: Context, enabled: Boolean, hour: Int, minute: Int, freq: String) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, WhatsAppExactAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                9022,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
            if (!enabled) return

            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) {
                    val days = when (freq) {
                        "Weekly" -> 7
                        "Monthly" -> 30
                        else -> 1
                    }
                    add(Calendar.DAY_OF_YEAR, days)
                }
            }

            val triggerAt = target.timeInMillis
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }.onFailure {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }
}
