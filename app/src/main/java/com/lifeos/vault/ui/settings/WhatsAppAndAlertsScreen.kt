package com.lifeos.vault.ui.settings

import android.content.Intent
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
    var whatsappNumber by remember { mutableStateOf("+91 98765 43210") }
    var isEditingNumber by remember { mutableStateOf(false) }

    var dailySummaryOn by remember { mutableStateOf(true) }
    var udharRemindersOn by remember { mutableStateOf(true) }
    var emiBillAlertsOn by remember { mutableStateOf(true) }
    var expiryGuardOn by remember { mutableStateOf(true) }

    val sendLocalWhatsAppIntent: (String) -> Unit = { message ->
        val encoded = Uri.encode(message)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded"))
        try { context.startActivity(intent) } catch (_: Exception) { }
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
                IconButton(onClick = { }) { Icon(Icons.Default.HelpOutline, "Help", tint = TextSecondary) }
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
                            Icon(Icons.Default.Chat, null, tint = Color(0xFF25D366), modifier = Modifier.size(20.dp))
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
                                IconButton(onClick = { isEditingNumber = !isEditingNumber }) {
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
                            Switch(checked = dailySummaryOn, onCheckedChange = { dailySummaryOn = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldPrimary))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Daily Spend Summary (9:00 PM)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Receive daily end-of-day ledger summary via WhatsApp", color = TextSecondary, fontSize = 10.sp)
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = EmeraldBadgeBg, border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))) {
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
                Icon(Icons.Default.Chat, null, tint = Color.White, modifier = Modifier.size(20.dp))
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
