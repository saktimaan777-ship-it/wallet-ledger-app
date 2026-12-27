package com.lifeos.vault.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.ui.settings.*

data class FeatureTileItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null
)

@Composable
fun LedgerHomeScreen(
    padding: PaddingValues,
    summary: MonthlySummaryEntity,
    records: List<RecordEntity>,
    expiringCount: Int,
    onPickBillPhoto: () -> Unit,
    onQuickAddEntry: () -> Unit,
    onAskAi: (String) -> String,
    onOpenScanner: () -> Unit,
    onOpenEntries: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var showAiDialog by remember { mutableStateOf(false) }
    var aiQuery by remember { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("Apne bills, warranty, udhar ya kharche ke baare mein kuch bhi poochein (100% Offline).") }

    val features = remember(records.size, expiringCount) {
        listOf(
            FeatureTileItem("warranty", "Warranty Vault", if (expiringCount > 0) "$expiringCount Expiring Soon" else "Active Protection", Icons.Default.CheckCircle, if (expiringCount > 0) "$expiringCount" else null),
            FeatureTileItem("udhar", "Udhar & Split", "₹${summary.pendingUdhar.toInt()} Pending", Icons.Default.Person),
            FeatureTileItem("bills", "Bills & Utility", "Electricity, Gas, WiFi", Icons.Default.List),
            FeatureTileItem("medicine", "Medicine Expiry", "Batch & Expiry Guard", Icons.Default.Favorite),
            FeatureTileItem("emi", "EMI & Subs", "Auto-Debit Reminders", Icons.Default.DateRange),
            FeatureTileItem("fuel", "Fuel & Mileage", "Trip & Petrol Log", Icons.Default.Place),
            FeatureTileItem("refunds", "Return & Refunds", "₹${summary.pendingRefunds.toInt()} Tracked", Icons.Default.Refresh),
            FeatureTileItem("tax", "Tax & 80C Vault", "Deductible Receipts", Icons.Default.ShoppingCart),
            FeatureTileItem("attendance", "Work & Attendance", "Shift & Duty Log", Icons.Default.AccountCircle),
            FeatureTileItem("gullak", "Gullak Savings", "Goal & Cash Stash", Icons.Default.Star),
            FeatureTileItem("ids", "ID & Doc Cards", "Encrypted Local Copies", Icons.Default.Star)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(padding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
    ) {
        // 1. Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldPrimary),
                        contentAlignment = Alignment.Center
                    ) { val homeCtx = androidx.compose.ui.platform.LocalContext.current
                        val homeProfileFile = remember { java.io.File(homeCtx.filesDir, "user_profile.jpg") }
                        val homeProfileBmp = remember(homeProfileFile.lastModified()) {
                            if (homeProfileFile.exists()) android.graphics.BitmapFactory.decodeFile(homeProfileFile.absolutePath) else null
                        }
                        if (homeProfileBmp != null) {
                            androidx.compose.foundation.Image(
                                bitmap = homeProfileBmp.asImageBitmap(),
                                contentDescription = "User Profile",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.AccountCircle, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        } }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Wallet Ledger", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("🔒 AES-256 Offline Vault", color = EmeraldPrimary, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { showAiDialog = true }) {
                        Icon(Icons.Default.Star, "Ask AI", tint = EmeraldPrimary)
                    }
                    
                }
            }
        }

        // 2. Hero Balance & Monthly Spend Card with Month Selector & Direct Filters
        item {
            val ymFmt = remember { java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()) }
            val currentMonthStr = remember(summary.yearMonth) {
                summary.yearMonth.ifBlank { ymFmt.format(java.util.Date()) }
            }
            var selectedMonth by remember(currentMonthStr) { mutableStateOf(currentMonthStr) }
            var showMonthMenu by remember { mutableStateOf(false) }

            val monthOptions = remember(records, currentMonthStr) {
                val set = linkedSetOf(currentMonthStr)
                val cal = java.util.Calendar.getInstance()
                repeat(12) {
                    set.add(ymFmt.format(cal.time))
                    cal.add(java.util.Calendar.MONTH, -1)
                }
                records.forEach { r ->
                    runCatching { set.add(recordMonthOf(r)) }
                }
                set.toList()
            }

            fun recordMonthOf(r: RecordEntity): String = runCatching {
                val f = r.javaClass.declaredFields.firstOrNull {
                    it.name in listOf("timestamp", "createdAt", "dateMillis", "updatedAt")
                }?.apply { isAccessible = true }
                val ts = (f?.get(r) as? Long) ?: System.currentTimeMillis()
                ymFmt.format(java.util.Date(ts))
            }.getOrDefault(currentMonthStr)

            val monthRecords = remember(records, selectedMonth) {
                records.filter { r -> recordMonthOf(r) == selectedMonth }
            }
            val displaySpend = if (selectedMonth == currentMonthStr) {
                summary.totalSpend.toInt()
            } else {
                monthRecords.filter { !it.moduleType.equals("INCOME", true) }.sumOf { it.amount }.toInt()
            }
            val displayIncome = if (selectedMonth == currentMonthStr) {
                summary.totalIncome.toInt()
            } else {
                monthRecords.filter { it.moduleType.equals("INCOME", true) }.sumOf { it.amount }.toInt()
            }
            val displayCount = if (selectedMonth == currentMonthStr && monthRecords.isEmpty()) {
                records.size
            } else {
                monthRecords.size
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CardBorder),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth().background(
                    Brush.linearGradient(listOf(Color(0xFF103127), Color(0xFF131C19))),
                    RoundedCornerShape(20.dp)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Surface(
                                onClick = { showMonthMenu = true },
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF0E1714),
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Text(
                                    "Monthly Spend ($selectedMonth) ▾",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showMonthMenu,
                                onDismissRequest = { showMonthMenu = false }
                            ) {
                                monthOptions.forEach { mOpt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (mOpt == currentMonthStr) "$mOpt (Current)" else mOpt,
                                                fontWeight = if (mOpt == selectedMonth) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedMonth = mOpt
                                            showMonthMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { onOpenEntries("All") },
                            shape = CircleShape,
                            color = EmeraldBadgeBg
                        ) {
                            Text(
                                "$displayCount Entries",
                                color = EmeraldPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("₹$displaySpend", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryMiniPill("Income", "₹$displayIncome", EmeraldPrimary, Modifier.weight(1f))
                        SummaryMiniPill("Cash Wallet", "₹${summary.cashBalance.toInt()}", TextPrimary, Modifier.weight(1f))
                        SummaryMiniPill(
                            label = "Udhar Due",
                            value = "₹${summary.pendingUdhar.toInt()}",
                            valueColor = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenEntries("UDHAR_DUE") }
                        )
                    }
                }
            }
        }

        // 3. Quick Actions Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionChip(Icons.Default.AddCircle, "Add Entry", EmeraldPrimary, Modifier.weight(1f), onQuickAddEntry)
                QuickActionChip(Icons.Default.Search, "Smart Scan", EmeraldPrimary, Modifier.weight(1f), onOpenScanner)
                QuickActionChip(Icons.Default.AddCircle, "Gallery Bill", EmeraldPrimary, Modifier.weight(1f), onPickBillPhoto)
                QuickActionChip(Icons.Default.List, "All Entries", EmeraldPrimary, Modifier.weight(1f)) { onOpenEntries("All") }
            }
        }

        // 4. Smart Modules Grid (2 Columns)
        item {
            Text("Smart Vault Modules", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        items(features.chunked(2).size) { rowIndex ->
            val pair = features.chunked(2)[rowIndex]
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { item ->
                    Surface(
                        onClick = {
                        val t = item.title.lowercase()
                        val fKey = when {
                            t.contains("warranty") -> "WARRANTY"
                            t.contains("udhar") -> "UDHAR"
                            t.contains("bill") -> "BILL"
                            t.contains("medicine") -> "MEDICINE"
                            t.contains("emi") -> "EMI"
                            t.contains("fuel") -> "FUEL"
                            t.contains("return") || t.contains("refund") -> "REFUND"
                            t.contains("tax") || t.contains("80c") -> "TAX_80C"
                            else -> "All"
                        }
                        onOpenEntries(fKey)
                    },
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Box(
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldBadgeBg),
                                    contentAlignment = Alignment.Center
                                ) { Icon(item.icon, null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp)) }
                                if (item.badge != null) {
                                    Surface(shape = CircleShape, color = Color(0xFF2E2210)) {
                                        Text(item.badge, color = Color(0xFFF59E0B), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(item.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(item.subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }

    if (showAiDialog) {
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            containerColor = CardDark,
            title = { Text("Ask Offline Vault AI", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(aiAnswer, color = EmeraldPrimary, fontSize = 13.sp)
                    OutlinedTextField(
                        value = aiQuery,
                        onValueChange = { aiQuery = it },
                        label = { Text("e.g. Total spend or Sony warranty?") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { if (aiQuery.isNotBlank()) aiAnswer = onAskAi(aiQuery) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text("Ask", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showAiDialog = false }) { Text("Close", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun SummaryMiniPill(label: String, value: String, valueColor: Color, modifier: Modifier, onClick: (() -> Unit)? = null) {
    val clickMod = if (onClick != null) modifier.clickable { onClick() } else modifier
    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF0E1714), modifier = clickMod) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, color = TextSecondary, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun QuickActionChip(icon: ImageVector, label: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = CardDark,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
