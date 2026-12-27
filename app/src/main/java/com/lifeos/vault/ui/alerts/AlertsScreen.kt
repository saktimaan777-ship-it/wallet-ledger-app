package com.lifeos.vault.ui.alerts

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.data.db.AppDatabase
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.ui.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class InteractiveAlertCardModel(
    val id: String,
    val record: RecordEntity?,
    val title: String,
    val summary: String,
    val category: String, // Return, Warranty, EMI/Bill, SMS/Notification, Subscription, Medicine
    val sourceBadge: String,
    val timestampLabel: String,
    val primaryActionLabel: String,
    val accentColor: Color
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
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.create(context).lifeOsDao() }

    // Collapsed by default
    var filterExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val selectedCategories = remember { mutableStateListOf<String>() }
    val dismissedAlertIds = remember { mutableStateListOf<String>() }

    val filterCategories = listOf(
        "Return",
        "Warranty",
        "EMI/Bill",
        "SMS/Notification",
        "Subscription",
        "Medicine"
    )

    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val alertCards = remember(records, expiringRecords, dismissedAlertIds.toList()) {
        val combined = (expiringRecords + records).distinctBy { it.id }
        val built = mutableListOf<InteractiveAlertCardModel>()

        for (rec in combined) {
            val alertKey = "rec_${rec.id}"
            if (dismissedAlertIds.contains(alertKey)) continue

            val sourceMeta = runCatching {
                JSONObject(rec.metadataJson).optString("source", "")
            }.getOrDefault("")

            val isReturn = rec.status == "PENDING_REFUND" || rec.moduleType == "REFUND"
            val isWarranty = rec.moduleType == "WARRANTY" || (rec.expiryOrDueTimestamp != null && rec.moduleType == "BILL")
            val isUdharOrBill = rec.status == "PENDING_UDHAR" || rec.moduleType in listOf("EMI", "BILL", "UTILITY", "UDHAR")
            val isSms = sourceMeta.equals("SMS", true) || sourceMeta.equals("NOTIFICATION", true)
            val isMedicine = rec.moduleType == "MEDICINE"
            val isSub = rec.title.contains("subscription", true) || rec.title.contains("netflix", true) || rec.title.contains("prime", true)

            if (isReturn || isWarranty || isUdharOrBill || isSms || isMedicine || isSub) {
                val cat = when {
                    isReturn -> "Return"
                    isWarranty -> "Warranty"
                    isMedicine -> "Medicine"
                    isSub -> "Subscription"
                    isSms -> "SMS/Notification"
                    else -> "EMI/Bill"
                }
                val actionLabel = when {
                    isReturn -> "Track Refund"
                    isUdharOrBill -> "Mark Paid"
                    isWarranty -> "Open Bill"
                    else -> "Mark Paid"
                }
                val accent = when (cat) {
                    "Return" -> Color(0xFFF59E0B)
                    "Warranty" -> Color(0xFF38BDF8)
                    "Medicine" -> Color(0xFFFB7185)
                    "Subscription" -> Color(0xFFA78BFA)
                    "SMS/Notification" -> Color(0xFF2DD4BF)
                    else -> EmeraldPrimary
                }
                built.add(
                    InteractiveAlertCardModel(
                        id = alertKey,
                        record = rec,
                        title = rec.title,
                        summary = "${rec.merchantOrPerson} • ₹${rec.amount.toInt()} (${rec.status})",
                        category = cat,
                        sourceBadge = sourceMeta.ifBlank { rec.paymentMode },
                        timestampLabel = dateFmt.format(Date(rec.expiryOrDueTimestamp ?: rec.timestamp)),
                        primaryActionLabel = actionLabel,
                        accentColor = accent
                    )
                )
            }
        }
        built
    }

    val activeFilterCount = selectedCategories.size + if (searchQuery.isNotBlank()) 1 else 0

    val visibleAlerts = remember(alertCards, selectedCategories.toList(), searchQuery) {
        alertCards.filter { item ->
            val matchesCat = selectedCategories.isEmpty() || selectedCategories.contains(item.category)
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, true) ||
                item.summary.contains(searchQuery, true)
            matchesCat && matchesQuery
        }
    }

    fun iconForCategory(cat: String): ImageVector = when (cat) {
        "Return" -> Icons.Default.Refresh
        "Warranty" -> Icons.Default.CheckCircle
        "Medicine" -> Icons.Default.Favorite
        "Subscription" -> Icons.Default.DateRange
        "SMS/Notification" -> Icons.Default.Notifications
        else -> Icons.Default.Warning
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(padding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
    ) {
        // Clean Header + Collapsed-by-default Filter Chip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Alerts & Reminders", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${visibleAlerts.size} active alert(s)", color = TextSecondary, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { filterExpanded = !filterExpanded },
                        shape = CircleShape,
                        color = if (filterExpanded || activeFilterCount > 0) EmeraldBadgeBg else CardDark,
                        border = BorderStroke(1.dp, if (filterExpanded || activeFilterCount > 0) EmeraldPrimary else CardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, null, tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                                color = if (activeFilterCount > 0) EmeraldPrimary else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, "Alert Rules", tint = TextSecondary)
                    }
                }
            }
        }

        // Smooth Expandable Filter Chips Panel
        item {
            AnimatedVisibility(visible = filterExpanded) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search alerts...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filterCategories.forEach { cat ->
                                val isSel = selectedCategories.contains(cat)
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        if (isSel) selectedCategories.remove(cat) else selectedCategories.add(cat)
                                    },
                                    label = { Text(cat, fontSize = 11.sp) }
                                )
                            }
                        }
                        if (activeFilterCount > 0) {
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedCategories.clear()
                                }
                            ) {
                                Text("Clear Filters", color = DangerRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (visibleAlerts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = EmeraldPrimary, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("All Caught Up!", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "No pending returns, expiring warranties, or due bills match your filter.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            items(visibleAlerts, key = { it.id }) { alert ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, alert.accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(alert.accentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(iconForCategory(alert.category), null, tint = alert.accentColor, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(alert.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Surface(
                                        shape = CircleShape,
                                        color = alert.accentColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            alert.sourceBadge,
                                            color = alert.accentColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(alert.summary, color = TextSecondary, fontSize = 12.sp)
                                Text("${alert.category} • ${alert.timestampLabel}", color = TextSecondary.copy(alpha = 0.8f), fontSize = 10.sp)
                            }
                        }

                        // Interactive CTA Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val rec = alert.record
                                    if (rec != null) {
                                        if (alert.primaryActionLabel == "Open Bill") {
                                            onShareRecord(rec)
                                        } else {
                                            val newStatus = if (rec.status == "PENDING_REFUND") "REFUNDED" else "SETTLED"
                                            scope.launch(Dispatchers.IO) {
                                                dao.updateRecord(rec.copy(status = newStatus))
                                            }
                                            Toast.makeText(context, "Updated to $newStatus", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = alert.accentColor),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(alert.primaryActionLabel, color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    dismissedAlertIds.add(alert.id)
                                    Toast.makeText(context, "Alert dismissed", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Dismiss", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
