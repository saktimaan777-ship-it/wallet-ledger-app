package com.lifeos.vault.ui.entries

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.data.export.ExportFormat
import com.lifeos.vault.data.export.LedgerExporter
import com.lifeos.vault.ui.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllSavedEntriesScreen(
    padding: PaddingValues,
    records: List<RecordEntity>,
    onPickBillPhoto: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onShareRecord: (RecordEntity) -> Unit,
    initialFilter: String = "All"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.create(context).lifeOsDao() }

    // Collapsible Multi-Filter State (Collapsed by default)
    var filterExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSource by remember { mutableStateOf("All") }
    var selectedPaymentMode by remember { mutableStateOf("All") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf("All") }
    var selectedDateWindow by remember { mutableStateOf("All Time") }

    // Apply incoming deep-link filter (e.g., "UDHAR_DUE" from Home Udhar Due card)
    LaunchedEffect(initialFilter) {
        when (initialFilter.uppercase(Locale.getDefault())) {
            "UDHAR_DUE" -> {
                selectedCategory = "UDHAR"
                selectedStatus = "PENDING_UDHAR"
            }
            "ALL", "" -> {
                selectedCategory = "All"
                selectedStatus = "All"
            }
            else -> {
                selectedCategory = initialFilter.uppercase(Locale.getDefault())
                selectedStatus = "All"
            }
        }
    }

    // Touch-revealed row action state & Edit dialog state
    var focusedRecordId by remember { mutableStateOf<Long?>(null) }
    var expandedMenuRecordId by remember { mutableStateOf<Long?>(null) }
    var editingRecord by remember { mutableStateOf<RecordEntity?>(null) }

    // Long-press multi-select state
    val selectedIds = remember { mutableStateListOf<Long>() }
    val isMultiSelectMode = selectedIds.isNotEmpty()
    var showBatchShareSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = isMultiSelectMode || filterExpanded || editingRecord != null) {
        when {
            editingRecord != null -> editingRecord = null
            isMultiSelectMode -> selectedIds.clear()
            filterExpanded -> filterExpanded = false
        }
    }

    fun detectSourceTag(rec: RecordEntity): String {
        val metaSource = runCatching {
            JSONObject(rec.metadataJson).optString("source", "").uppercase(Locale.getDefault())
        }.getOrDefault("")
        if (metaSource.isNotBlank()) return metaSource
        if (!rec.encryptedVoiceProofPath.isNullOrBlank()) return "VOICE"
        if (!rec.encryptedFilePath.isNullOrBlank()) return "SCAN"
        val pm = rec.paymentMode.uppercase(Locale.getDefault())
        if (pm == "UPI" || pm == "BANK") return pm
        return "MANUAL"
    }

    fun sourceIconFor(sourceTag: String): ImageVector {
        return when (sourceTag) {
            "VOICE" -> Icons.Default.Call
            "SCAN", "OCR", "FILE" -> Icons.Default.List
            "SMS", "NOTIFICATION" -> Icons.Default.Notifications
            "UPI", "BANK", "CARD" -> Icons.Default.AccountCircle
            else -> Icons.Default.Edit
        }
    }

    val activeFilterCount = listOf(
        selectedSource != "All",
        selectedPaymentMode != "All",
        selectedCategory != "All",
        selectedStatus != "All",
        selectedDateWindow != "All Time",
        searchQuery.isNotBlank()
    ).count { it }

    val filteredRecords = remember(
        records,
        searchQuery,
        selectedSource,
        selectedPaymentMode,
        selectedCategory,
        selectedStatus,
        selectedDateWindow
    ) {
        val now = System.currentTimeMillis()
        val calStartMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
        }.timeInMillis

        records.filter { rec ->
            val src = detectSourceTag(rec)
            val matchesQuery = searchQuery.isBlank() ||
                rec.title.contains(searchQuery, true) ||
                rec.merchantOrPerson.contains(searchQuery, true)
            val matchesSource = selectedSource == "All" || src.equals(selectedSource, true)
            val matchesMode = selectedPaymentMode == "All" || rec.paymentMode.equals(selectedPaymentMode, true)
            val matchesCat = selectedCategory == "All" || rec.moduleType.equals(selectedCategory, true)
            val matchesStatus = selectedStatus == "All" || rec.status.equals(selectedStatus, true)
            val matchesDate = when (selectedDateWindow) {
                "Today" -> (now - rec.timestamp) <= 24L * 60 * 60 * 1000
                "Last 7 Days" -> (now - rec.timestamp) <= 7L * 24 * 60 * 60 * 1000
                "This Month" -> rec.timestamp >= calStartMonth
                else -> true
            }
            matchesQuery && matchesSource && matchesMode && matchesCat && matchesStatus && matchesDate
        }
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            if (isMultiSelectMode) {
                Surface(
                    color = Color(0xFF102A22),
                    border = BorderStroke(1.dp, EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = padding.calculateBottomPadding())
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedIds.clear() }) {
                                Icon(Icons.Default.Close, "Cancel selection", tint = TextPrimary)
                            }
                            Text(
                                "${selectedIds.size} Selected",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = {
                                    if (selectedIds.size == filteredRecords.size) {
                                        selectedIds.clear()
                                    } else {
                                        selectedIds.clear()
                                        selectedIds.addAll(filteredRecords.map { it.id })
                                    }
                                }
                            ) {
                                Text(
                                    if (selectedIds.size == filteredRecords.size) "None" else "All (${filteredRecords.size})",
                                    color = EmeraldPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Button(
                            onClick = { showBatchShareSheet = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Selected", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = inner.calculateTopPadding(), bottom = if (isMultiSelectMode) inner.calculateBottomPadding() else padding.calculateBottomPadding())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
        ) {
            // Compact Header + Collapsed Filter Pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Saved Entries", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${filteredRecords.size} of ${records.size} records • Long-press to multi-select",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Surface(
                        onClick = { filterExpanded = !filterExpanded },
                        shape = CircleShape,
                        color = if (filterExpanded || activeFilterCount > 0) EmeraldBadgeBg else CardDark,
                        border = BorderStroke(1.dp, if (filterExpanded || activeFilterCount > 0) EmeraldPrimary else CardBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.Search, null, tint = EmeraldPrimary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                                color = if (activeFilterCount > 0) EmeraldPrimary else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (filterExpanded) "▲" else "▼", color = EmeraldPrimary, fontSize = 10.sp)
                        }
                    }
                }
            }

            // Expandable Multi-Filter Panel (Collapsed by default)
            item {
                AnimatedVisibility(visible = filterExpanded) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search title or merchant...", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            FilterChipRow(
                                label = "Source",
                                options = listOf("All", "VOICE", "SCAN", "FILE", "SMS", "UPI", "MANUAL"),
                                selected = selectedSource,
                                onSelect = { selectedSource = it }
                            )
                            FilterChipRow(
                                label = "Payment Mode",
                                options = listOf("All", "UPI", "CASH", "BANK", "CARD"),
                                selected = selectedPaymentMode,
                                onSelect = { selectedPaymentMode = it }
                            )
                            FilterChipRow(
                                label = "Category",
                                options = listOf("All", "EXPENSE", "INCOME", "UDHAR", "BILL", "REFUND", "WARRANTY", "MEDICINE", "EMI", "FUEL"),
                                selected = selectedCategory,
                                onSelect = { selectedCategory = it }
                            )
                            FilterChipRow(
                                label = "Status",
                                options = listOf("All", "SETTLED", "PENDING_UDHAR", "PENDING_REFUND"),
                                selected = selectedStatus,
                                onSelect = { selectedStatus = it }
                            )
                            FilterChipRow(
                                label = "Date Range",
                                options = listOf("All Time", "Today", "Last 7 Days", "This Month"),
                                selected = selectedDateWindow,
                                onSelect = { selectedDateWindow = it }
                            )

                            if (activeFilterCount > 0) {
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedSource = "All"
                                        selectedPaymentMode = "All"
                                        selectedCategory = "All"
                                        selectedStatus = "All"
                                        selectedDateWindow = "All Time"
                                    }
                                ) {
                                    Text("Reset All Filters", color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (filteredRecords.isEmpty()) {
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
                            Text("No Matching Entries", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Adjust your active filters or capture a receipt, voice note, or manual entry in Scan.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                items(filteredRecords, key = { it.id }) { rec ->
                    val sourceTag = detectSourceTag(rec)
                    val isChecked = selectedIds.contains(rec.id)
                    val isTouched = focusedRecordId == rec.id

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isChecked) Color(0xFF102A22) else CardDark,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isChecked -> EmeraldPrimary
                                isTouched -> EmeraldPrimary.copy(alpha = 0.55f)
                                else -> CardBorder
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    if (isMultiSelectMode) {
                                        if (isChecked) selectedIds.remove(rec.id) else selectedIds.add(rec.id)
                                    } else {
                                        focusedRecordId = if (isTouched) null else rec.id
                                    }
                                },
                                onLongClick = {
                                    if (!isChecked) selectedIds.add(rec.id)
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isMultiSelectMode) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) selectedIds.add(rec.id) else selectedIds.remove(rec.id)
                                    }
                                )
                            }

                            // Leftmost Accurate Source Icon
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EmeraldBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    sourceIconFor(sourceTag),
                                    contentDescription = sourceTag,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    "${rec.merchantOrPerson} • ${rec.moduleType} • $sourceTag",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                                Text(
                                    "${dateFmt.format(Date(rec.timestamp))} • ${rec.status}",
                                    color = TextSecondary.copy(alpha = 0.8f),
                                    fontSize = 10.sp
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "₹${rec.amount.toInt()}",
                                    color = if (rec.moduleType == "INCOME") EmeraldPrimary else TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(rec.paymentMode, color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }

                            // Touch-Revealed Three-Dot Menu (⋮)
                            if (!isMultiSelectMode && isTouched) {
                                Box {
                                    IconButton(onClick = { expandedMenuRecordId = rec.id }) {
                                        Icon(Icons.Default.MoreVert, "Actions", tint = TextPrimary)
                                    }
                                    DropdownMenu(
                                        expanded = expandedMenuRecordId == rec.id,
                                        onDismissRequest = { expandedMenuRecordId = null }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Edit") },
                                            onClick = {
                                                expandedMenuRecordId = null
                                                editingRecord = rec
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            onClick = {
                                                expandedMenuRecordId = null
                                                onShareRecord(rec)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = DangerRed) },
                                            onClick = {
                                                expandedMenuRecordId = null
                                                scope.launch(Dispatchers.IO) {
                                                    dao.deleteRecordById(rec.id)
                                                }
                                                Toast.makeText(context, "Entry deleted", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Record Dialog
    val targetEdit = editingRecord
    if (targetEdit != null) {
        var editTitle by remember(targetEdit.id) { mutableStateOf(targetEdit.title) }
        var editParty by remember(targetEdit.id) { mutableStateOf(targetEdit.merchantOrPerson) }
        var editAmount by remember(targetEdit.id) { mutableStateOf(targetEdit.amount.toInt().toString()) }
        var editStatus by remember(targetEdit.id) { mutableStateOf(targetEdit.status) }

        AlertDialog(
            onDismissRequest = { editingRecord = null },
            containerColor = CardDark,
            title = { Text("Edit Entry", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editParty,
                        onValueChange = { editParty = it },
                        label = { Text("Merchant / Person") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editAmount,
                        onValueChange = { editAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SETTLED", "PENDING_UDHAR", "PENDING_REFUND").forEach { st ->
                            FilterChip(
                                selected = editStatus == st,
                                onClick = { editStatus = st },
                                label = { Text(st, fontSize = 10.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = targetEdit.copy(
                            title = editTitle.ifBlank { targetEdit.title },
                            merchantOrPerson = editParty.ifBlank { targetEdit.merchantOrPerson },
                            amount = editAmount.toDoubleOrNull() ?: targetEdit.amount,
                            status = editStatus
                        )
                        scope.launch(Dispatchers.IO) {
                            dao.updateRecord(updated)
                        }
                        editingRecord = null
                        Toast.makeText(context, "Entry updated", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingRecord = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Batch Share Selected Format Bottom Sheet (PDF, Excel/CSV, Text)
    if (showBatchShareSheet) {
        val chosenRecords = remember(records, selectedIds.toList()) {
            records.filter { selectedIds.contains(it.id) }
        }
        val batchSummary = remember(chosenRecords) {
            val ym = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            MonthlySummaryEntity(
                yearMonth = ym,
                totalSpend = chosenRecords.filter { it.moduleType != "INCOME" }.sumOf { it.amount },
                totalIncome = chosenRecords.filter { it.moduleType == "INCOME" }.sumOf { it.amount },
                cashBalance = 0.0,
                pendingUdhar = chosenRecords.filter { it.status == "PENDING_UDHAR" }.sumOf { it.amount },
                pendingRefunds = chosenRecords.filter { it.status == "PENDING_REFUND" }.sumOf { it.amount }
            )
        }

        ModalBottomSheet(
            onDismissRequest = { showBatchShareSheet = false },
            containerColor = CardDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Share ${chosenRecords.size} Selected Entries",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Choose export format to share via Android Share Sheet:",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                ExportFormat.entries.forEach { fmt ->
                    Surface(
                        onClick = {
                            showBatchShareSheet = false
                            selectedIds.clear()
                            LedgerExporter.exportAndShare(context, fmt, batchSummary, chosenRecords)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0E1714),
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(fmt.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Share ›", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun FilterChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                FilterChip(
                    selected = selected == opt,
                    onClick = { onSelect(opt) },
                    label = { Text(opt, fontSize = 11.sp) }
                )
            }
        }
    }
}
