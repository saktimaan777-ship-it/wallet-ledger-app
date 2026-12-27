package com.lifeos.vault.ui.home

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.ui.settings.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class FeatureTileItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val moduleFilter: String,
    val howItWorksTitle: String,
    val howItWorksSteps: List<String>,
    val emptyHint: String,
    val ctaLabel: String,
    val badge: String? = null
)

enum class PeriodFilterMode { MONTH, YEAR, CUSTOM_RANGE }

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenEntries: (String) -> Unit = {},
    onOpenIncomeSettings: () -> Unit = {},
    onOpenCashWallet: () -> Unit = {}
) {
    val context = LocalContext.current
    var showAiSheet by remember { mutableStateOf(false) }
    var aiQuery by remember { mutableStateOf("") }
    var aiAnswer by remember {
        mutableStateOf("Ask anything about your spending, Udhar dues, upcoming bills, or return & warranty deadlines.")
    }
    var selectedModule by remember { mutableStateOf<FeatureTileItem?>(null) }

    // Period & Calendar Filter State
    val nowCal = remember { Calendar.getInstance() }
    var periodMode by remember { mutableStateOf(PeriodFilterMode.MONTH) }
    var selectedYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var selectedMonthIdx by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) } // 0..11
    var customStartMillis by remember {
        mutableStateOf(
            Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
        )
    }
    var customEndMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    var showPeriodTypeSheet by remember { mutableStateOf(false) }
    var showMonthGridDialog by remember { mutableStateOf(false) }
    var showYearPickerDialog by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    // Hierarchical BackHandler for Home sub-pages & sheets
    BackHandler(
        enabled = selectedModule != null || showAiSheet || showPeriodTypeSheet || showMonthGridDialog || showYearPickerDialog || showDateRangeDialog
    ) {
        when {
            showDateRangeDialog -> showDateRangeDialog = false
            showMonthGridDialog -> showMonthGridDialog = false
            showYearPickerDialog -> showYearPickerDialog = false
            showPeriodTypeSheet -> showPeriodTypeSheet = false
            showAiSheet -> showAiSheet = false
            selectedModule != null -> selectedModule = null
        }
    }

    fun recordTimestamp(r: RecordEntity): Long = runCatching {
        val f = r.javaClass.declaredFields.firstOrNull {
            it.name in listOf("timestamp", "createdAt", "dateMillis", "updatedAt")
        }?.apply { isAccessible = true }
        (f?.get(r) as? Long) ?: System.currentTimeMillis()
    }.getOrDefault(System.currentTimeMillis())

    val monthNames = remember {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yy", Locale.getDefault()) }

    val periodLabel = remember(periodMode, selectedYear, selectedMonthIdx, customStartMillis, customEndMillis) {
        when (periodMode) {
            PeriodFilterMode.MONTH -> "${monthNames[selectedMonthIdx]} $selectedYear"
            PeriodFilterMode.YEAR -> "Year $selectedYear"
            PeriodFilterMode.CUSTOM_RANGE -> "${dateFmt.format(Date(customStartMillis))} - ${dateFmt.format(Date(customEndMillis))}"
        }
    }

    val filteredRecords = remember(records, periodMode, selectedYear, selectedMonthIdx, customStartMillis, customEndMillis) {
        records.filter { r ->
            val ts = recordTimestamp(r)
            val c = Calendar.getInstance().apply { timeInMillis = ts }
            when (periodMode) {
                PeriodFilterMode.MONTH ->
                    c.get(Calendar.YEAR) == selectedYear && c.get(Calendar.MONTH) == selectedMonthIdx
                PeriodFilterMode.YEAR ->
                    c.get(Calendar.YEAR) == selectedYear
                PeriodFilterMode.CUSTOM_RANGE -> {
                    val startDay = Calendar.getInstance().apply {
                        timeInMillis = customStartMillis
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    val endDay = Calendar.getInstance().apply {
                        timeInMillis = customEndMillis
                        set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
                    ts in startDay..endDay
                }
            }
        }
    }

    val isCurrentMonth = periodMode == PeriodFilterMode.MONTH &&
        selectedYear == nowCal.get(Calendar.YEAR) &&
        selectedMonthIdx == nowCal.get(Calendar.MONTH)

    val walletPrefs = remember { context.getSharedPreferences("lifeos_wallet_prefs", Context.MODE_PRIVATE) }
    val savedSalary = walletPrefs.getFloat("monthly_salary_amount", 0f).toInt()
    val savedCashBalance = if (walletPrefs.contains("cash_wallet_balance")) {
        walletPrefs.getFloat("cash_wallet_balance", summary.cashBalance.toFloat()).toInt()
    } else {
        summary.cashBalance.toInt()
    }

    val displaySpend = if (isCurrentMonth && filteredRecords.isEmpty()) {
        summary.totalSpend.toInt()
    } else {
        filteredRecords.filter { !it.moduleType.equals("INCOME", true) }.sumOf { it.amount }.toInt()
    }

    val computedPeriodIncome = filteredRecords.filter { it.moduleType.equals("INCOME", true) }.sumOf { it.amount }.toInt()
    val displayIncome = when {
        computedPeriodIncome > 0 -> computedPeriodIncome
        isCurrentMonth && summary.totalIncome.toInt() > 0 -> summary.totalIncome.toInt()
        savedSalary > 0 -> savedSalary
        else -> 0
    }

    val displayCount = if (isCurrentMonth && filteredRecords.isEmpty()) records.size else filteredRecords.size

    // Pruned & Reordered Smart Vault Modules (Return & Refund #1, Warranty Vault lower, Tax & Gullak removed)
    val features = remember(expiringCount, summary) {
        listOf(
            FeatureTileItem(
                id = "refunds",
                title = "Return & Refund",
                subtitle = "₹${summary.pendingRefunds.toInt()} Tracked",
                icon = Icons.Default.Refresh,
                moduleFilter = "REFUND",
                howItWorksTitle = "How Return & Refund Guard Works",
                howItWorksSteps = listOf(
                    "Log any online or store purchase with a return/replacement window.",
                    "Track pending refund credits from merchants until money hits your bank or UPI.",
                    "Get alerted before the return window closes so you never miss a refund deadline."
                ),
                emptyHint = "No pending returns or refunds right now. Add a purchase return to track its payout.",
                ctaLabel = "+ Add Return / Refund"
            ),
            FeatureTileItem(
                id = "udhar",
                title = "Udhar Khata",
                subtitle = "₹${summary.pendingUdhar.toInt()} Pending",
                icon = Icons.Default.AccountCircle,
                moduleFilter = "UDHAR",
                howItWorksTitle = "How Udhar Khata Works",
                howItWorksSteps = listOf(
                    "Record money lent to or borrowed from friends, colleagues, or shopkeepers.",
                    "Send 1-tap polite WhatsApp payment reminders directly from each entry.",
                    "Mark dues settled in one tap to keep your net balance accurate."
                ),
                emptyHint = "No pending Udhar entries. Tap below to record money given or taken.",
                ctaLabel = "+ Add Udhar Entry"
            ),
            FeatureTileItem(
                id = "bills",
                title = "Bills & Receipts",
                subtitle = "GST & Auto-OCR",
                icon = Icons.Default.List,
                moduleFilter = "BILL",
                howItWorksTitle = "How Bills & Receipts Vault Works",
                howItWorksSteps = listOf(
                    "Scan paper receipts or import PDFs/photos—OCR extracts merchant, date, and amount.",
                    "Every bill copy is encrypted locally inside your offline AES-256 vault.",
                    "Search any past invoice instantly by merchant name or amount."
                ),
                emptyHint = "No bills logged yet. Scan a receipt or add a bill manually.",
                ctaLabel = "+ Add / Scan Bill"
            ),
            FeatureTileItem(
                id = "medicine",
                title = "Medicine & Rx",
                subtitle = "Batch & Expiry",
                icon = Icons.Default.Favorite,
                moduleFilter = "MEDICINE",
                howItWorksTitle = "How Medicine & Rx Guard Works",
                howItWorksSteps = listOf(
                    "Save prescriptions, strips, and medical bills with expiry dates.",
                    "Receive early alerts before medicines expire so you avoid unsafe doses.",
                    "Keep family medical expenses organized in one searchable log."
                ),
                emptyHint = "No medicines or prescriptions saved yet.",
                ctaLabel = "+ Add Medicine / Rx"
            ),
            FeatureTileItem(
                id = "emi",
                title = "EMI & Loans",
                subtitle = "Auto-Debit Guard",
                icon = Icons.Default.DateRange,
                moduleFilter = "EMI",
                howItWorksTitle = "How EMI & Loans Tracker Works",
                howItWorksSteps = listOf(
                    "Track monthly home, vehicle, or gadget EMIs and recurring subscriptions.",
                    "Monitor upcoming debit dates so your bank balance is always ready.",
                    "See total monthly fixed commitments at a glance."
                ),
                emptyHint = "No EMI or recurring loan entries recorded yet.",
                ctaLabel = "+ Add EMI / Loan"
            ),
            FeatureTileItem(
                id = "warranty",
                title = "Warranty Vault",
                subtitle = "Expiry & Claims",
                icon = Icons.Default.Lock,
                moduleFilter = "WARRANTY",
                howItWorksTitle = "How Warranty Vault Works",
                howItWorksSteps = listOf(
                    "Store electronics, appliance, and vehicle invoices with warranty duration.",
                    "Get automatic countdown reminders 30 and 7 days before warranty expires.",
                    "Pull up the encrypted invoice PDF/photo immediately at any service center."
                ),
                emptyHint = "No active warranties stored yet. Add an appliance or gadget invoice.",
                ctaLabel = "+ Add Warranty Item",
                badge = if (expiringCount > 0) "$expiringCount Due" else null
            ),
            FeatureTileItem(
                id = "fuel",
                title = "Fuel & Travel",
                subtitle = "Mileage & Trips",
                icon = Icons.Default.Place,
                moduleFilter = "FUEL",
                howItWorksTitle = "How Fuel & Travel Log Works",
                howItWorksSteps = listOf(
                    "Log petrol, diesel, EV charging, FASTag tolls, and train/flight tickets.",
                    "Compare monthly commute and travel spend across custom date ranges.",
                    "Export clean travel expense reports for TA/reimbursement claims."
                ),
                emptyHint = "No fuel or travel entries logged yet.",
                ctaLabel = "+ Add Fuel / Travel"
            ),
            FeatureTileItem(
                id = "attendance",
                title = "Work & Attendance",
                subtitle = "Shift & Duty Log",
                icon = Icons.Default.CheckCircle,
                moduleFilter = "ATTENDANCE",
                howItWorksTitle = "How Work & Attendance Log Works",
                howItWorksSteps = listOf(
                    "Mark daily duty shifts, overtime, outstation tours, or leave days.",
                    "Keep a timestamped personal record for allowance and payslip verification.",
                    "Filter logs by month or custom date range anytime."
                ),
                emptyHint = "No work or shift logs recorded yet.",
                ctaLabel = "+ Log Shift / Duty"
            ),
            FeatureTileItem(
                id = "ids",
                title = "ID & Doc Cards",
                subtitle = "Encrypted Local Copies",
                icon = Icons.Default.Info,
                moduleFilter = "ID_CARD",
                howItWorksTitle = "How ID & Doc Cards Vault Works",
                howItWorksSteps = listOf(
                    "Keep offline encrypted copies of PAN, Aadhaar, DL, RC, and insurance cards.",
                    "100% offline AES-256 storage—zero cloud upload or third-party tracking.",
                    "Access vital card numbers quickly even in low-network areas."
                ),
                emptyHint = "No ID or document cards saved yet.",
                ctaLabel = "+ Add ID / Document"
            )
        )
    }

    // Dedicated Interactive Smart Vault Module Screen
    val activeModule = selectedModule
    if (activeModule != null) {
        SmartVaultModuleDetailScreen(
            module = activeModule,
            records = records,
            padding = padding,
            onBack = { selectedModule = null },
            onAddItem = {
                selectedModule = null
                onQuickAddEntry()
            },
            onOpenInEntries = {
                val filter = activeModule.moduleFilter
                selectedModule = null
                onOpenEntries(filter)
            }
        )
        return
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
        // 1. Top Header (Profile Avatar + Title + AI Star Button)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val homeProfileFile = remember { File(context.filesDir, "user_profile.jpg") }
                    val homeProfileBmp = remember(homeProfileFile.lastModified()) {
                        if (homeProfileFile.exists()) BitmapFactory.decodeFile(homeProfileFile.absolutePath) else null
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (homeProfileBmp != null) {
                            Image(
                                bitmap = homeProfileBmp.asImageBitmap(),
                                contentDescription = "User Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.AccountCircle, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Wallet Ledger", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Offline-First • AES-256 Encrypted", color = EmeraldPrimary, fontSize = 11.sp)
                    }
                }
                IconButton(
                    onClick = { showAiSheet = true },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(CardDark)
                ) {
                    Icon(Icons.Default.Star, "Ledger AI Assistant", tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }

        // 2. Main Balance & Interactive Period Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CardBorder),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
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
                        Surface(
                            onClick = { showPeriodTypeSheet = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0E1714),
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Default.DateRange, null, tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    periodLabel,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("▾", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            onClick = { onOpenEntries("All") },
                            shape = CircleShape,
                            color = EmeraldBadgeBg
                        ) {
                            Text(
                                "$displayCount Entries ›",
                                color = EmeraldPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Total Spend ($periodLabel)", color = TextSecondary, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "₹$displaySpend",
                        color = TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryMiniPill(
                            label = "Income",
                            value = "₹$displayIncome",
                            valueColor = EmeraldPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenIncomeSettings
                        )
                        SummaryMiniPill(
                            label = "Cash Wallet",
                            value = "₹$savedCashBalance",
                            valueColor = TextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenCashWallet
                        )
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

        // 3. Smart Vault Modules Grid (2 Columns - Pruned & Reordered)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Smart Vault Modules", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Tap to open", color = TextSecondary, fontSize = 11.sp)
            }
        }
        items(features.chunked(2).size) { rowIndex ->
            val pair = features.chunked(2)[rowIndex]
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { item ->
                    Surface(
                        onClick = { selectedModule = item },
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(EmeraldBadgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(item.icon, null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                                }
                                if (item.badge != null) {
                                    Surface(shape = CircleShape, color = Color(0xFF2E2210)) {
                                        Text(
                                            item.badge,
                                            color = Color(0xFFF59E0B),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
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

    // Period Mode Selector Sheet
    if (showPeriodTypeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPeriodTypeSheet = false },
            containerColor = CardDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Dashboard Period", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Filter your Home dashboard spend, income, and entries by date range, month, or year.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Surface(
                    onClick = {
                        showPeriodTypeSheet = false
                        showDateRangeDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E1714),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Custom Date Range", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Pick exact From Date to To Date", color = TextSecondary, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.DateRange, null, tint = EmeraldPrimary)
                    }
                }
                Surface(
                    onClick = {
                        showPeriodTypeSheet = false
                        showMonthGridDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E1714),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Month + Year Picker", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Choose any month across years", color = TextSecondary, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.DateRange, null, tint = EmeraldPrimary)
                    }
                }
                Surface(
                    onClick = {
                        showPeriodTypeSheet = false
                        showYearPickerDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E1714),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Full Year Picker", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("View entire annual summary", color = TextSecondary, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.DateRange, null, tint = EmeraldPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Material 3 Custom DateRangePickerDialog
    if (showDateRangeDialog) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        rangeState.selectedStartDateMillis?.let { customStartMillis = it }
                        rangeState.selectedEndDateMillis?.let { customEndMillis = it }
                        periodMode = PeriodFilterMode.CUSTOM_RANGE
                        showDateRangeDialog = false
                    }
                ) {
                    Text("Apply Range", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier.height(420.dp),
                title = {
                    Text(
                        "Select From & To Date",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    }

    // Month + Year Grid Picker Dialog
    if (showMonthGridDialog) {
        var tempYear by remember { mutableIntStateOf(selectedYear) }
        AlertDialog(
            onDismissRequest = { showMonthGridDialog = false },
            containerColor = CardDark,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { tempYear -= 1 }) {
                        Text("‹", color = EmeraldPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("$tempYear", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { tempYear += 1 }) {
                        Text("›", color = EmeraldPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    monthNames.chunked(3).forEachIndexed { rIdx, rowMonths ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowMonths.forEachIndexed { cIdx, mLabel ->
                                val mIdx = rIdx * 3 + cIdx
                                val isSel = tempYear == selectedYear && mIdx == selectedMonthIdx && periodMode == PeriodFilterMode.MONTH
                                Surface(
                                    onClick = {
                                        selectedYear = tempYear
                                        selectedMonthIdx = mIdx
                                        periodMode = PeriodFilterMode.MONTH
                                        showMonthGridDialog = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) EmeraldPrimary else Color(0xFF0E1714),
                                    border = BorderStroke(1.dp, if (isSel) EmeraldPrimary else CardBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            mLabel,
                                            color = if (isSel) Color.White else TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMonthGridDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Year Picker Dialog
    if (showYearPickerDialog) {
        val currentY = nowCal.get(Calendar.YEAR)
        val years = remember { ((currentY - 5)..(currentY + 1)).toList().reversed() }
        AlertDialog(
            onDismissRequest = { showYearPickerDialog = false },
            containerColor = CardDark,
            title = { Text("Select Year", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    years.forEach { yr ->
                        val isSel = periodMode == PeriodFilterMode.YEAR && selectedYear == yr
                        Surface(
                            onClick = {
                                selectedYear = yr
                                periodMode = PeriodFilterMode.YEAR
                                showYearPickerDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) EmeraldPrimary else Color(0xFF0E1714),
                            border = BorderStroke(1.dp, if (isSel) EmeraldPrimary else CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "$yr",
                                color = if (isSel) Color.White else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showYearPickerDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    // Interactive Ledger AI Assistant ModalBottomSheet
    if (showAiSheet) {
        val aiPrefs = remember { context.getSharedPreferences("lifeos_ai_prefs", Context.MODE_PRIVATE) }
        val configuredKey = remember { aiPrefs.getString("gemini_api_key", "")?.trim().orEmpty() }
        val engineBadge = if (configuredKey.isNotEmpty()) "Connected AI + Offline Engine" else "Offline Ledger AI Ready"
        val quickPrompts = remember {
            listOf(
                "Total spend this month?",
                "Pending Udhar dues?",
                "Upcoming bill & warranty expiry?",
                "Cash vs Income summary?"
            )
        }

        ModalBottomSheet(
            onDismissRequest = { showAiSheet = false },
            containerColor = CardDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ledger AI Assistant", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = CircleShape, color = EmeraldBadgeBg) {
                        Text(
                            engineBadge,
                            color = EmeraldPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Suggested Questions
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickPrompts.chunked(2).forEach { rowPrompts ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowPrompts.forEach { prompt ->
                                Surface(
                                    onClick = {
                                        aiQuery = prompt
                                        aiAnswer = onAskAi(prompt)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF0E1714),
                                    border = BorderStroke(1.dp, CardBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        prompt,
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Answer Output Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E1714),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        aiAnswer,
                        color = EmeraldPrimary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = aiQuery,
                        onValueChange = { aiQuery = it },
                        placeholder = { Text("Ask about bills, dues, warranties...", color = TextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (aiQuery.isNotBlank()) {
                                aiAnswer = onAskAi(aiQuery)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ask", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun SmartVaultModuleDetailScreen(
    module: FeatureTileItem,
    records: List<RecordEntity>,
    padding: PaddingValues,
    onBack: () -> Unit,
    onAddItem: () -> Unit,
    onOpenInEntries: () -> Unit
) {
    var howItWorksExpanded by remember { mutableStateOf(true) }
    val moduleRecords = remember(records, module.moduleFilter) {
        records.filter { it.moduleType.equals(module.moduleFilter, ignoreCase = true) }
    }
    val totalAmount = remember(moduleRecords) { moduleRecords.sumOf { it.amount }.toInt() }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
                    }
                    Column {
                        Text(module.title, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(module.subtitle, color = EmeraldPrimary, fontSize = 11.sp)
                    }
                }
                TextButton(onClick = onOpenInEntries) {
                    Text("All in Entries ›", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = inner.calculateTopPadding(), bottom = padding.calculateBottomPadding())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
        ) {
            // Expandable "How It Works" Card
            item {
                Surface(
                    onClick = { howItWorksExpanded = !howItWorksExpanded },
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF102A22),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    module.howItWorksTitle,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                if (howItWorksExpanded) "Hide ▲" else "Show ▼",
                                color = EmeraldPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        AnimatedVisibility(visible = howItWorksExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                module.howItWorksSteps.forEachIndexed { idx, step ->
                                    Text(
                                        "${idx + 1}. $step",
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Module Summary Metrics Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Tracked Items", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("${moduleRecords.size}", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Total Value", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("₹$totalAmount", color = EmeraldPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // Primary CTA Button
            item {
                Button(
                    onClick = onAddItem,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(module.ctaLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Active Items List or Helpful Empty State
            if (moduleRecords.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(module.icon, null, tint = EmeraldPrimary, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Nothing Logged Yet", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                module.emptyHint,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            } else {
                items(moduleRecords) { rec ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                val sub = listOfNotNull(
                                    rec.merchantOrPerson.takeIf { it.isNotBlank() },
                                    rec.paymentMode.takeIf { it.isNotBlank() },
                                    rec.status.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(sub, color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                            Text(
                                "₹${rec.amount.toInt()}",
                                color = EmeraldPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E1714),
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = TextSecondary, fontSize = 10.sp)
                if (onClick != null) {
                    Text("›", color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
