package com.lifeos.vault.ui.entries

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.data.export.ExportFormat
import com.lifeos.vault.ui.settings.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AllSavedEntriesScreen(
    padding: PaddingValues,
    records: List<RecordEntity>,
    onPickBillPhoto: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onShareRecord: (RecordEntity) -> Unit,
    initialFilter: String = "All"
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    val filters = listOf("All", "BILL", "EXPENSE", "INCOME", "UDHAR", "MEDICINE", "FUEL", "EMI", "WARRANTY", "REFUND", "TAX_80C", "UDHAR_DUE")

    val filtered = remember(records, searchQuery, selectedFilter) {
        records.filter { rec ->
            val matchesFilter = when (selectedFilter.uppercase()) {
                "ALL" -> true
                "WARRANTY" -> rec.expiryOrDueTimestamp != null || rec.moduleType.equals("WARRANTY", true)
                "REFUND" -> rec.status.contains("REFUND", true) || rec.title.contains("refund", true) || rec.title.contains("return", true)
                "TAX_80C" -> rec.isTaxDeductible
                        "UDHAR_DUE" -> rec.moduleType.equals("UDHAR", true) && rec.status.contains("PENDING", true)
                else -> rec.moduleType.equals(selectedFilter, ignoreCase = true)
            }
            val matchesSearch = searchQuery.isBlank() ||
                rec.title.contains(searchQuery, ignoreCase = true) ||
                rec.merchantOrPerson.contains(searchQuery, ignoreCase = true) ||
                rec.metadataJson.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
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
            Text("Saved Entries (${filtered.size})", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = onPickBillPhoto) {
                    Icon(Icons.Default.AddCircle, "Import Bill", tint = EmeraldPrimary)
                }
                IconButton(onClick = { onExport(ExportFormat.PDF) }) {
                    Icon(Icons.Default.Share, "Export PDF", tint = EmeraldPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search title, merchant, serial, IMEI...", color = TextSecondary, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = EmeraldPrimary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardDark,
                unfocusedContainerColor = CardDark,
                focusedBorderColor = EmeraldPrimary,
                unfocusedBorderColor = CardBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { f ->
                val active = selectedFilter == f
                Surface(
                    onClick = { selectedFilter = f },
                    shape = CircleShape,
                    color = if (active) EmeraldPrimary else CardDark,
                    border = BorderStroke(1.dp, if (active) EmeraldPrimary else CardBorder)
                ) {
                    Text(
                        text = f,
                        color = if (active) Color.White else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(filtered, key = { it.id }) { rec ->
                val dateStr = remember(rec.timestamp) {
                    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(rec.timestamp))
                }
                val isIncome = rec.moduleType.equals("INCOME", ignoreCase = true)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(EmeraldBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.List, null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("${rec.merchantOrPerson.ifBlank { rec.moduleType }} • $dateStr", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(shape = RoundedCornerShape(6.dp), color = EmeraldBadgeBg) {
                                    Text(rec.paymentMode, color = EmeraldPrimary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                if (rec.expiryOrDueTimestamp != null) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFF2E2210)) {
                                        Text("Warranty / Due Guard", color = Color(0xFFF59E0B), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isIncome) "+" else "-"}₹${rec.amount.toInt()}",
                                color = if (isIncome) EmeraldPrimary else TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            IconButton(onClick = { onShareRecord(rec) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Share, "Share", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
