package com.lifeos.vault.ui.settings

import android.content.Intent
import android.app.TimePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import android.app.AlarmManager
import android.os.Build
import android.provider.Settings
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import com.lifeos.vault.worker.WhatsAppExactAlarmReceiver
import com.lifeos.vault.worker.WhatsAppReminderWorker
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WhatsAppAndAlertsScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE) }

    var whatsappNumber by remember { mutableStateOf(prefs.getString("wa_number", "+917827468019") ?: "+917827468019") }
    var isEditingNumber by remember { mutableStateOf(false) }

    var dailySummaryOn by remember { mutableStateOf(prefs.getBoolean("daily_summary_on", true)) }
    var udharRemindersOn by remember { mutableStateOf(prefs.getBoolean("udhar_on", true)) }
    var emiBillAlertsOn by remember { mutableStateOf(prefs.getBoolean("emi_on", true)) }
    var expiryGuardOn by remember { mutableStateOf(prefs.getBoolean("expiry_on", true)) }

    var schedHour by remember { mutableIntStateOf(prefs.getInt("wa_hour", 21)) }
    var schedMinute by remember { mutableIntStateOf(prefs.getInt("wa_minute", 0)) }
    var schedFreq by remember { mutableStateOf(prefs.getString("wa_freq", "Daily") ?: "Daily") }
    var showFreqDialog by remember { mutableStateOf(false) }

    fun formatTime12(h: Int, m: Int): String {
        val amPm = if (h >= 12) "PM" else "AM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.getDefault(), "%02d:%02d %s", h12, m, amPm)
    }

    val timeLabel = formatTime12(schedHour, schedMinute)

    fun scheduleWhatsAppWork(enabled: Boolean, hour: Int, minute: Int, freq: String) {
        val wm = WorkManager.getInstance(context)
        val workName = "lifeos_wa_summary_schedule"
        if (!enabled) {
            wm.cancelUniqueWork(workName)
            WhatsAppExactAlarmReceiver.scheduleExactAlarm(context, false, hour, minute, freq)
            return
        }
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(10_000L)
        val repeatDays = when (freq) {
            "Weekly" -> 7L
            "Monthly" -> 30L
            else -> 1L
        }
        val req = PeriodicWorkRequestBuilder<WhatsAppReminderWorker>(repeatDays, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.UPDATE, req)
        WhatsAppExactAlarmReceiver.scheduleExactAlarm(context, enabled, hour, minute, freq)
    }

    val sendLocalWhatsAppIntent: (String) -> Unit = { message ->
        val digits = whatsappNumber.filter { it.isDigit() }
        val encoded = Uri.encode(message)
        val url = if (digits.isNotEmpty()) "https://wa.me/$digits?text=$encoded" else "https://wa.me/?text=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try { context.startActivity(intent) } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp not installed on device", Toast.LENGTH_SHORT).show()
        }
    }

    if (showFreqDialog) {
        AlertDialog(
            onDismissRequest = { showFreqDialog = false },
            title = { Text("Select Schedule Frequency") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Daily", "Weekly", "Monthly").forEach { option ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (schedFreq == option) EmeraldBadgeBg else CardDark,
                            border = BorderStroke(1.dp, if (schedFreq == option) EmeraldPrimary else CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    schedFreq = option
                                    prefs.edit().putString("wa_freq", option).apply()
                                    showFreqDialog = false
                                    TimePickerDialog(
                                        context,
                                        { _, pickedH, pickedM ->
                                            schedHour = pickedH
                                            schedMinute = pickedM
                                            val lbl = formatTime12(pickedH, pickedM)
                                            prefs.edit()
                                                .putInt("wa_hour", pickedH)
                                                .putInt("wa_minute", pickedM)
                                                .putString("wa_time_label", lbl)
                                                .putBoolean("daily_summary_on", true)
                                                .apply()
                                            dailySummaryOn = true
                                            scheduleWhatsAppWork(true, pickedH, pickedM, option)
                                            Toast.makeText(context, "Scheduled $option WhatsApp alert at $lbl", Toast.LENGTH_SHORT).show()
                                        },
                                        schedHour,
                                        schedMinute,
                                        false
                                    ).show()
                                }
                        ) {
                            Text(
                                text = option,
                                color = if (schedFreq == option) EmeraldPrimary else TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFreqDialog = false }) { Text("Close") }
            }
        )
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary) }
                    Text("WhatsApp & Alerts", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
                Surface(shape = CircleShape, color = EmeraldBadgeBg, border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))) {
                    Text("Local Intent Mode", color = EmeraldPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                IconButton(onClick = { }) { Icon(Icons.Default.Info, "Help", tint = TextSecondary) }
            }
        },
        bottomBar = bottomBar
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = CardDark, border = BorderStroke(1.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Send, null, tint = Color(0xFF25D366), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Your WhatsApp Number", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = whatsappNumber,
                            onValueChange = { whatsappNumber = it },
                            enabled = isEditingNumber,
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = {
                                        if (isEditingNumber) {
                                            prefs.edit().putString("wa_number", whatsappNumber.trim()).apply()
                                            Toast.makeText(context, "WhatsApp number saved", Toast.LENGTH_SHORT).show()
                                        }
                                        isEditingNumber = !isEditingNumber
                                    }) {
                                    Icon(if (isEditingNumber) Icons.Default.Check else Icons.Default.Edit, "Edit", tint = EmeraldPrimary)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledContainerColor = Color(0xFF101815),
                                focusedContainerColor = Color(0xFF101815),
                                disabledBorderColor = CardBorder,
                                focusedBorderColor = EmeraldPrimary,
                                disabledTextColor = TextPrimary,
                                focusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                            checked = dailySummaryOn,
                            onCheckedChange = {
                                dailySummaryOn = it
                                prefs.edit().putBoolean("daily_summary_on", it).apply()
                                scheduleWhatsAppWork(it, schedHour, schedMinute, schedFreq)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldPrimary)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$schedFreq Spend Summary ($timeLabel)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Scheduled $schedFreq alert to send summary on WhatsApp", color = TextSecondary, fontSize = 10.sp)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldBadgeBg,
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable { showFreqDialog = true }
                        ) {
                                Text("📅 Custom", color = EmeraldPrimary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
            item {
                SettingsGroupCard(title = "Automated Alert Triggers") {
                    SimpleToggleItem("Udhar & Split Payment Reminders", "Alert for pending money lent or owed", udharRemindersOn) { udharRemindersOn = it }
                    HorizontalDivider(color = CardBorder)
                    SimpleToggleItem("EMI, Subscription & Bill Due Alerts", "Reminders before auto-debit and due dates", emiBillAlertsOn) { emiBillAlertsOn = it }
                    HorizontalDivider(color = CardBorder)
                    SimpleToggleItem("Warranty & Medicine Expiry Guard", "Countdown alerts before warranties or medicines lapse", expiryGuardOn) { expiryGuardOn = it }
                }
            }
            item {
                SettingsGroupCard(title = "Quick WhatsApp Dispatch") {
                                        WhatsAppDispatchRow("Send Test Notification Now", "Preview live ledger summary & 1-tap WhatsApp open") {
                        val testReq = OneTimeWorkRequestBuilder<WhatsAppReminderWorker>()
                            .setInputData(workDataOf("is_test" to true))
                            .build()
                        WorkManager.getInstance(context).enqueue(testReq)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                            if (!am.canScheduleExactAlarms()) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                                }
                            }
                        }
                        Toast.makeText(context, "Test alert sent! Check notification shade.", Toast.LENGTH_SHORT).show()
                    }
                    HorizontalDivider(color = CardBorder)
                    WhatsAppDispatchRow("Send Udhar Reminder", "Select contact to send pending split/udhar reminder") {
                        sendLocalWhatsAppIntent("Hi, gentle reminder regarding our pending Ledger balance.")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    WhatsAppDispatchRow("Share Encrypted Bill Copy", "Send WebP/PDF bill receipt securely") {
                        sendLocalWhatsAppIntent("Sharing bill receipt copy from my offline Ledger Vault.")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    WhatsAppDispatchRow("Export Monthly Ledger PDF", "Share itemized monthly statement") {
                        sendLocalWhatsAppIntent("Monthly Ledger Summary attached.")
                    }
                }
            }
            item {
                Text(
                    text = "🔒 All messages are dispatched locally via the WhatsApp app. Zero server storage.",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun SimpleToggleItem(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldPrimary))
    }
}

@Composable
fun WhatsAppDispatchRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(12.dp), color = Color(0xFF18221F), border = BorderStroke(1.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF25D366)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Send, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = TextSecondary, fontSize = 11.sp)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
        }
    }
}
