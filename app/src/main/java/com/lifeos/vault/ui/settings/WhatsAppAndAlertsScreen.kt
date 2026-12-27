package com.lifeos.vault.ui.settings

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.data.db.AppDatabase
import com.lifeos.vault.service.SmsUpiParserEngine
import com.lifeos.vault.worker.LedgerAutomationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun WhatsAppAndAlertsScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("lifeos_wa_prefs", Context.MODE_PRIVATE) }

    var dailySummaryOn by remember { mutableStateOf(prefs.getBoolean("daily_summary_on", true)) }
    var waNumber by remember { mutableStateOf(prefs.getString("wa_number", "+917827468019").orEmpty()) }
    var waFreq by remember { mutableStateOf(prefs.getString("wa_freq", "Daily").orEmpty()) }
    var waHour by remember { mutableIntStateOf(prefs.getInt("wa_hour", 21)) }
    var waMinute by remember { mutableIntStateOf(prefs.getInt("wa_minute", 0)) }
    var waTimeLabel by remember { mutableStateOf(prefs.getString("wa_time_label", "09:00 PM").orEmpty()) }
    var nextRunLabel by remember { mutableStateOf(prefs.getString("wa_next_run", "Today, 09:00 PM").orEmpty()) }
    var lastStatusLabel by remember { mutableStateOf(prefs.getString("wa_last_status", "Ready • Not yet triggered").orEmpty()) }

    // Notification Listener & Test Parser State
    var listenerActive by remember { mutableStateOf(SmsUpiParserEngine.isListenerEnabled(context)) }
    var smsAutoOn by remember { mutableStateOf(prefs.getBoolean("sms_auto_parser_on", true)) }
    var sampleSmsInput by remember {
        mutableStateOf("Rs. 450.00 debited from A/c XX4321 via UPI to Swiggy Instamart. Ref No 612948102934.")
    }
    var parserTestResult by remember { mutableStateOf<String?>(null) }

    fun syncSchedule() {
        prefs.edit()
            .putBoolean("daily_summary_on", dailySummaryOn)
            .putString("wa_number", waNumber)
            .putString("wa_freq", waFreq)
            .putInt("wa_hour", waHour)
            .putInt("wa_minute", waMinute)
            .putString("wa_time_label", waTimeLabel)
            .apply()
        LedgerAutomationScheduler.scheduleWhatsAppReport(context, dailySummaryOn, waHour, waMinute, waFreq)
        nextRunLabel = prefs.getString("wa_next_run", "Scheduled").orEmpty()
    }

    Scaffold(containerColor = BgDark, bottomBar = bottomBar) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("‹ Back", color = EmeraldPrimary, fontWeight = FontWeight.Bold) }
                    Text("WhatsApp Reports & Smart Parser", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 1. WhatsApp Scheduled Reports Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("WhatsApp Ledger Scheduler", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("WorkManager periodic summary with 1-tap WhatsApp send", color = TextSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = dailySummaryOn,
                                onCheckedChange = {
                                    dailySummaryOn = it
                                    syncSchedule()
                                }
                            )
                        }

                        OutlinedTextField(
                            value = waNumber,
                            onValueChange = { waNumber = it },
                            label = { Text("Recipient WhatsApp Number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Daily", "Weekly", "Monthly").forEach { f ->
                                FilterChip(
                                    selected = waFreq == f,
                                    onClick = {
                                        waFreq = f
                                        syncSchedule()
                                    },
                                    label = { Text(f, fontSize = 12.sp) }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            waHour = h
                                            waMinute = m
                                            val amPm = if (h >= 12) "PM" else "AM"
                                            val h12 = if (h % 12 == 0) 12 else h % 12
                                            waTimeLabel = String.format(Locale.getDefault(), "%02d:%02d %s", h12, m, amPm)
                                            syncSchedule()
                                        },
                                        waHour,
                                        waMinute,
                                        false
                                    ).show()
                                }
                            ) {
                                Text("Time: $waTimeLabel", color = EmeraldPrimary, fontSize = 12.sp)
                            }
                        }

                        // Next Scheduled Run & Last Delivery Status
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0E1714),
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Next Scheduled Run: $nextRunLabel", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("Last Delivery Status: $lastStatusLabel", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    syncSchedule()
                                    Toast.makeText(context, "Schedule updated ($nextRunLabel)", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Schedule", color = TextPrimary, fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    syncSchedule()
                                    LedgerAutomationScheduler.triggerTestReportNow(context)
                                    lastStatusLabel = "Test report queued just now"
                                    Toast.makeText(context, "Test report notification fired!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Send Test Report Now", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. Smart Notification Listener & Zero-Server SMS/UPI Auto-Parser Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Smart Notification & UPI Parser", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("Zero-server local extraction (OTPs discarded in 1ms RAM)", color = TextSecondary, fontSize = 11.sp)
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (listenerActive) EmeraldBadgeBg else Color(0xFF3F1D1D)
                            ) {
                                Text(
                                    if (listenerActive) "ACTIVE" else "PERMISSION NEEDED",
                                    color = if (listenerActive) EmeraldPrimary else DangerRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Log Bank & UPI Notifications", color = TextPrimary, fontSize = 13.sp)
                            Switch(
                                checked = smsAutoOn,
                                onCheckedChange = {
                                    smsAutoOn = it
                                    prefs.edit().putBoolean("sms_auto_parser_on", it).apply()
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Notifications, null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Notification Listener Access", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = CardBorder)

                        Text("Interactive Test Parser", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = sampleSmsInput,
                            onValueChange = { sampleSmsInput = it },
                            label = { Text("Paste sample Bank / UPI SMS or Notification") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    listenerActive = SmsUpiParserEngine.isListenerEnabled(context)
                                    val parsed = SmsUpiParserEngine.parseMessage("Bank Alert", sampleSmsInput)
                                    parserTestResult = if (parsed.isFinancial) {
                                        "Extracted: ${parsed.summary}"
                                    } else {
                                        "Result: ${parsed.summary}"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Test Parser", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val parsed = SmsUpiParserEngine.parseMessage("Bank Alert", sampleSmsInput)
                                    if (parsed.isFinancial) {
                                        scope.launch(Dispatchers.IO) {
                                            AppDatabase.create(context).lifeOsDao().insertRecord(
                                                SmsUpiParserEngine.toRecordEntity(parsed, sampleSmsInput)
                                            )
                                        }
                                        Toast.makeText(context, "Saved parsed entry to Room!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "No valid transaction found", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save to Ledger", color = TextPrimary, fontSize = 12.sp)
                            }
                        }

                        if (parserTestResult != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldBadgeBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    parserTestResult.orEmpty(),
                                    color = EmeraldPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
