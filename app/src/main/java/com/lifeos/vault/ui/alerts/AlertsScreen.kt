package com.lifeos.vault.ui.alerts

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.ui.settings.*
import java.util.concurrent.TimeUnit

data class LiveAlertItem(
    val id: String,
    val title: String,
    val message: String,
    val category: String,
    val isUdhar: Boolean = false,
    val personName: String = "",
    val amountText: String = "",
    val record: RecordEntity? = null
)

@Composable
fun AlertsScreen(
    padding: PaddingValues,
    records: List<RecordEntity>,
    expiringRecords: List<RecordEntity>,
    onOpenSettings: () -> Unit,
    onShareRecord: (RecordEntity) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Vault & Docs", "Bills & EMI", "Budget & Udhar")

    val liveAlerts = remember(records, expiringRecords) {
        val list = mutableListOf<LiveAlertItem>()
        val now = System.currentTimeMillis()

        // 1. Expiring Warranties & Medicines (1-Week Guard)
        expiringRecords.forEach { rec ->
            val daysLeft = rec.expiryOrDueTimestamp?.let {
                TimeUnit.MILLISECONDS.toDays(it - now).coerceAtLeast(0)
            } ?: 5
            list.add(
                LiveAlertItem(
                    id = "exp_${rec.id}",
                    title = if (rec.moduleType == "MEDICINE") "Medicine Expiry Alert" else "Warranty Expiring Soon",
                    message = "${rec.title} expires in $daysLeft days. Tap to view receipt.",
                    category = "Vault & Docs",
                    record = rec
                )
            )
        }

        // 2. Pending Udhar Reminders (1-Tap WhatsApp)
        records.filter { it.status == "PENDING_UDHAR" || it.moduleType == "UDHAR" }.forEach { rec ->
            val who = rec.merchantOrPerson.ifBlank { rec.title }
            list.add(
                LiveAlertItem(
                    id = "udh_${rec.id}",
                    title = "Pending Udhar Reminder",
                    message = "$who owes ₹${rec.amount.toInt()}.",
                    category = "Budget & Udhar",
                    isUdhar = true,
                    personName = who,
                    amountText = "₹${rec.amount.toInt()}",
                    record = rec
                )
            )
        }

        // 3. Upcoming Bills & EMI
        records.filter { it.moduleType == "EMI" || it.moduleType == "BILL" }.take(5).forEach { rec ->
            list.add(
                LiveAlertItem(
                    id = "bill_${rec.id}",
                    title = "${rec.title} (${rec.moduleType})",
                    message = "₹${rec.amount.toInt()} logged via ${rec.paymentMode}.",
                    category = "Bills & EMI",
                    record = rec
                )
            )
        }

        // Fallback sample cards if vault is empty on first boot
        if (list.isEmpty()) {
            list.add(
                LiveAlertItem(
                    id = "demo_1",
                    title = "Warranty Guard Active",
                    message = "Add any bill with warranty—automatic alert triggers 7 days before expiry.",
                    category = "Vault & Docs"
                )
            )
            list.add(
                LiveAlertItem(
                    id = "demo_2",
                    title = "Fraud Shield Active",
                    message = "Duplicate bills are automatically blocked before saving (No Quarantine).",
                    category = "Vault & Docs"
                )
            )
        }
        list
    }

    val filtered = remember(liveAlerts, selectedCategory) {
        if (selectedCategory == "All") liveAlerts
        else liveAlerts.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(padding)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Alerts", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, "Alert Settings", tint = TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                val active = selectedCategory == cat
                val label = if (cat == "All") "All (${liveAlerts.size})" else cat
                Surface(
                    onClick = { selectedCategory = cat },
                    shape = CircleShape,
                    color = if (active) EmeraldPrimary else CardDark,
                    border = BorderStroke(1.dp, if (active) EmeraldPrimary else CardBorder)
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(filtered, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(EmeraldBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (item.isUdhar) Icons.Default.Handshake else Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(item.message, color = TextSecondary, fontSize = 13.sp)

                            if (item.isUdhar) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    onClick = {
                                        val msg = Uri.encode("Hi ${item.personName}, gentle reminder regarding pending ${item.amountText} in my Ledger.")
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$msg")))
                                        } catch (_: Exception) { }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldBadgeBg,
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.6f))
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Chat, null, tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Remind on WhatsApp", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else if (item.record != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    onClick = { onShareRecord(item.record) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF1A2521),
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Text("View / Share Receipt →", color = TextPrimary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
