package com.lifeos.vault.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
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
import com.lifeos.vault.data.export.ExportFormat

val BgDark = Color(0xFF0A0F0D)
val CardDark = Color(0xFF131C19)
val CardBorder = Color(0xFF1F2E29)
val EmeraldPrimary = Color(0xFF10B981)
val EmeraldBadgeBg = Color(0xFF14352B)
val TextPrimary = Color(0xFFF3F4F6)
val TextSecondary = Color(0xFF9CA3AF)
val DangerRed = Color(0xFFF87171)

enum class SettingsRoute { MAIN, WALLETS_ACCOUNTS, WHATSAPP_ALERTS, INCOME_SALARY, CASH_WALLET, THEME_CHART, CATEGORIES, LANGUAGE_PICKER, LOCK_SCREEN_VOICE }

@Composable
fun SettingsFlowHost(
    appLockEnabled: Boolean,
    cryptoLabel: String,
    onToggleAppLock: (Boolean) -> Unit,
    onExport: (ExportFormat) -> Unit,
    onCreatePrivateBackup: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onWipeAllData: () -> Unit,
    bottomBar: @Composable () -> Unit,
    initialRoute: SettingsRoute = SettingsRoute.MAIN,
    routeNonce: Int = 0,
    onBackToHome: (() -> Unit)? = null
) {
    var currentRoute by remember(initialRoute, routeNonce) { mutableStateOf(initialRoute) }
    BackHandler(enabled = currentRoute != SettingsRoute.MAIN) {
        if (onBackToHome != null && initialRoute != SettingsRoute.MAIN) {
            currentRoute = SettingsRoute.MAIN
            onBackToHome()
        } else {
            currentRoute = SettingsRoute.MAIN
        }
    }
    when (currentRoute) {
        SettingsRoute.INCOME_SALARY -> IncomeAutoSalaryScreen(
            onBack = {
                currentRoute = SettingsRoute.MAIN
                if (initialRoute == SettingsRoute.INCOME_SALARY) onBackToHome?.invoke()
            },
            bottomBar = bottomBar
        )
        SettingsRoute.CASH_WALLET -> CashWalletManagerScreen(
            onBack = {
                currentRoute = SettingsRoute.MAIN
                if (initialRoute == SettingsRoute.CASH_WALLET) onBackToHome?.invoke()
            },
            bottomBar = bottomBar
        )
        SettingsRoute.MAIN -> SettingsMainScreen(
            appLockEnabled = appLockEnabled,
            cryptoLabel = cryptoLabel,
            onToggleAppLock = onToggleAppLock,
            onExport = onExport,
            onCreatePrivateBackup = onCreatePrivateBackup,
            onOpenLanguagePicker = onOpenLanguagePicker,
            onWipeAllData = onWipeAllData,
            onOpenWallets = { currentRoute = SettingsRoute.WALLETS_ACCOUNTS },
            onOpenThemeChart = { currentRoute = SettingsRoute.THEME_CHART },
            onOpenCategories = { currentRoute = SettingsRoute.CATEGORIES },
            onOpenIncomePage = { currentRoute = SettingsRoute.INCOME_SALARY },
            onOpenCashPage = { currentRoute = SettingsRoute.CASH_WALLET },
            onOpenLockScreenVoice = { currentRoute = SettingsRoute.LOCK_SCREEN_VOICE },
            onOpenWhatsAppTriggers = { currentRoute = SettingsRoute.WHATSAPP_ALERTS },
            bottomBar = bottomBar
        )
        SettingsRoute.WALLETS_ACCOUNTS -> WalletsAndAccountsScreen(
            onBack = { currentRoute = SettingsRoute.MAIN },
            bottomBar = bottomBar
        )
        SettingsRoute.WHATSAPP_ALERTS -> WhatsAppAndAlertsScreen(
            onBack = { currentRoute = SettingsRoute.MAIN },
            bottomBar = bottomBar
        )
        SettingsRoute.THEME_CHART -> com.lifeos.vault.ui.theme.CircularColorChartPicker(
            onBack = { currentRoute = SettingsRoute.MAIN },
            bottomBar = bottomBar
        )
        SettingsRoute.CATEGORIES -> CategoriesManagerScreen(
            onBack = { currentRoute = SettingsRoute.MAIN },
            bottomBar = bottomBar
        )
        SettingsRoute.LANGUAGE_PICKER -> FiftyLanguageSettingsScreen(
            onBack = { currentRoute = SettingsRoute.MAIN },
            onSelectLanguage = { onOpenLanguagePicker() },
            bottomBar = bottomBar
        )
        SettingsRoute.LOCK_SCREEN_VOICE -> LockScreenVoiceControlScreen(
            onBack = { currentRoute = SettingsRoute.MAIN },
            bottomBar = bottomBar
        )
    }
}

@Composable
fun SettingsMainScreen(
    appLockEnabled: Boolean,
    cryptoLabel: String,
    onToggleAppLock: (Boolean) -> Unit,
    onExport: (ExportFormat) -> Unit,
    onCreatePrivateBackup: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onWipeAllData: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenWhatsAppTriggers: () -> Unit,
    onOpenThemeChart: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    onOpenIncomePage: () -> Unit = {},
    onOpenCashPage: () -> Unit = {},
    onOpenLockScreenVoice: () -> Unit = {},
    bottomBar: @Composable () -> Unit
) {
    var galleryCleanupOn by remember { mutableStateOf(true) }
    var smsParserOn by remember { mutableStateOf(true) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf("") }

    BackHandler(enabled = showResetConfirm || showExportDialog || infoDialogTitle != null) {
        when {
            infoDialogTitle != null -> infoDialogTitle = null
            showExportDialog -> showExportDialog = false
            showResetConfirm -> showResetConfirm = false
        }
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Settings", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        },
        bottomBar = bottomBar
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Appearance, Categories & Money Setup", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onOpenThemeChart, modifier = Modifier.weight(1f)) {
                                Text("Theme Color Chart", color = TextPrimary, fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = onOpenCategories, modifier = Modifier.weight(1f)) {
                                Text("Categories", color = TextPrimary, fontSize = 11.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onOpenIncomePage, modifier = Modifier.weight(1f)) {
                                Text("Income & Auto-Salary", color = TextPrimary, fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = onOpenCashPage, modifier = Modifier.weight(1f)) {
                                Text("Cash Wallet", color = TextPrimary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth().background(
                        Brush.horizontalGradient(listOf(Color(0xFF102A22), Color(0xFF131C19))),
                        RoundedCornerShape(16.dp)
                    )
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(EmeraldBadgeBg),
                            contentAlignment = Alignment.Center
                        ) { val ctx = androidx.compose.ui.platform.LocalContext.current
                                var avatarTick by remember { mutableIntStateOf(0) }
                                val profileFile = remember(avatarTick) { java.io.File(ctx.filesDir, "user_profile.jpg") }
                                val profileBmp = remember(avatarTick, profileFile.lastModified()) {
                                    if (profileFile.exists()) android.graphics.BitmapFactory.decodeFile(profileFile.absolutePath) else null
                                }
                                val avatarPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
                                ) { uri ->
                                    if (uri != null) {
                                        runCatching {
                                            ctx.contentResolver.openInputStream(uri)?.use { inp ->
                                                java.io.FileOutputStream(profileFile).use { out -> inp.copyTo(out) }
                                            }
                                            avatarTick++
                                            android.widget.Toast.makeText(ctx, "Profile photo updated!", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable {
                                            avatarPicker.launch(
                                                androidx.activity.result.PickVisualMediaRequest(
                                                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (profileBmp != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = profileBmp.asImageBitmap(),
                                            contentDescription = "User Photo",
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, "Upload Photo", tint = EmeraldPrimary, modifier = Modifier.size(28.dp))
                                    }
                                } }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wallet Ledger Vault", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(shape = RoundedCornerShape(6.dp), color = EmeraldBadgeBg, border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))) {
                                Text("🔒 100% Local • $cryptoLabel", color = EmeraldPrimary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                    }
                }
            }
            item {
                SettingsGroupCard("Security & Privacy") {
                    SettingsToggleRow(Icons.Default.Lock, "Biometric & AES-256 Vault Lock", "Secure hardware-level vault protection", appLockEnabled, onToggleAppLock)
                    HorizontalDivider(color = CardBorder)
                    SettingsToggleRow(Icons.Default.Delete, "Post-Encryption Gallery Auto-Cleanup", "Delete original photos after encrypted storage", galleryCleanupOn) { galleryCleanupOn = it }
                }
            }
            item {
                SettingsGroupCard("Automation & Alerts") {
                    SettingsNavRow(Icons.Default.Send, "WhatsApp & Alert Triggers", "Daily 9:00 PM • Reminders & Reports", Color(0xFF25D366), onClick = onOpenWhatsAppTriggers)
                    HorizontalDivider(color = CardBorder)
                    SettingsToggleRow(Icons.Default.Email, "Zero-Server SMS & UPI Parser", "Locally auto-log bank, UPI, and debit notifications", smsParserOn) { smsParserOn = it }
                    HorizontalDivider(color = CardBorder)
                    SettingsNavRow(Icons.Default.Call, "Lock-Screen Voice Locker", "Quick Settings tile, lock-screen capture & voice logs", onClick = onOpenLockScreenVoice)
                }
            }
            item {
                SettingsGroupCard("Accounts & Categories") {
                    SettingsNavRow(Icons.Default.AccountCircle, "Manage Wallets & Bank Accounts", "Offline local labels • UPI, Bank, Cards & Cash", onClick = onOpenWallets)
                    HorizontalDivider(color = CardBorder)
                    SettingsNavRow(Icons.Default.Info, "App Language (10 Languages + RTL)", "Change interface & voice prompt language", onClick = onOpenLanguagePicker)
                }
            }
            item {
                SettingsGroupCard("Data & Backup") {
                    SettingsNavRow(Icons.Default.Refresh, "Encrypted Backup & Phone Transfer (.enc)", "Zero-cloud offline backup & recovery", onClick = onCreatePrivateBackup)
                    HorizontalDivider(color = CardBorder)
                    SettingsNavRow(Icons.Default.Share, "Multi-Format Export (PDF, CSV, TXT)", "Export statements to Downloads/Wallet_Ledger_Exports/", onClick = { showExportDialog = true })
                }
            }
            item {
                SettingsGroupCard("App Info & Support") {
                    SettingsNavRow(Icons.Default.Lock, "Privacy Policy & Zero-Server Guarantee", "100% offline, private, zero data collection") {
                        infoDialogTitle = "Privacy Policy & Zero-Server Guarantee"
                        infoDialogBody = "• 100% Offline Vault: All bills, receipts, voice notes, and ledger records stay strictly on your phone.\n• AES-256 Encryption: Attached photos and backups are encrypted locally with Android Keystore.\n• Zero Cloud / Zero Tracking: No analytics, no ad SDKs, and no bank/UPI PINs are ever requested or uploaded."
                    }
                    HorizontalDivider(color = CardBorder)
                    SettingsNavRow(Icons.Default.Info, "App Version 1.0.0 (Offline Vault)", "All systems up to date", trailingText = "v1.0.0") {
                        infoDialogTitle = "Wallet Ledger • v1.0.0 (Offline AI)"
                        infoDialogBody = "• Engine: Offline ML Kit OCR + Local AI Payment & Category Classifier\n• Storage: Encrypted Room SQLite + Private File Vault\n• Support: Use the (?) Guide button on the top bar anytime for module help or encrypted backup recovery."
                    }
                    HorizontalDivider(color = CardBorder)
                    SettingsNavRow(Icons.Default.Delete, "Reset Local Data", "Permanently wipe all encrypted local data", DangerRed, DangerRed) { showResetConfirm = true }
                }
            }
        }

        if (showExportDialog) {
            AlertDialog(
                onDismissRequest = { showExportDialog = false },
                containerColor = CardDark,
                title = { Text("Export Ledger Statement", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showExportDialog = false; onExport(ExportFormat.PDF) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)) {
                            Text("Export as PDF", color = Color.White)
                        }
                        Button(onClick = { showExportDialog = false; onExport(ExportFormat.EXCEL_CSV) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)) {
                            Text("Export as Excel (CSV)", color = Color.White)
                        }
                        OutlinedButton(onClick = { showExportDialog = false; onExport(ExportFormat.TEXT) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Export as Plain Text", color = TextPrimary)
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showExportDialog = false }) { Text("Close", color = TextSecondary) } }
            )
        }

        infoDialogTitle?.let { dlgTitle ->
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            containerColor = CardDark,
            title = { Text(dlgTitle, color = EmeraldPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(infoDialogBody, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp) },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null }) {
                    Text("Got It", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showResetConfirm) {
            AlertDialog(
                onDismissRequest = { showResetConfirm = false },
                containerColor = CardDark,
                title = { Text("Wipe All Local Data?", color = DangerRed, fontWeight = FontWeight.Bold) },
                text = { Text("Yeh saare encrypted bills aur entries ko permanently delete kar dega.", color = TextSecondary) },
                confirmButton = { Button(onClick = { showResetConfirm = false; onWipeAllData() }, colors = ButtonDefaults.buttonColors(containerColor = DangerRed)) { Text("Delete Everything", color = Color.White) } },
                dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = TextPrimary) } }
            )
        }
    }
}

@Composable
fun SettingsGroupCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = CardDark, border = BorderStroke(1.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun SettingsNavRow(icon: ImageVector, title: String, subtitle: String, iconTint: Color = EmeraldPrimary, titleColor: Color = TextPrimary, trailingText: String? = null, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1A2622)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        if (trailingText != null) Text(trailingText, color = TextSecondary, fontSize = 12.sp)
        else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
    }
}

@Composable
fun SettingsToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1A2622)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldPrimary))
    }
}


@Composable
fun IncomeAutoSalaryScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("lifeos_wallet_prefs", android.content.Context.MODE_PRIVATE) }
    var salaryText by remember {
        mutableStateOf(
            prefs.getFloat("monthly_salary_amount", 0f).toInt().let { if (it > 0) it.toString() else "" }
        )
    }
    var paydayText by remember {
        mutableStateOf(prefs.getInt("monthly_salary_day", 1).toString())
    }
    var autoCreditEnabled by remember {
        mutableStateOf(prefs.getBoolean("auto_salary_credit_enabled", false))
    }
    var salarySource by remember {
        mutableStateOf(prefs.getString("monthly_salary_source", "Bank Salary Credit") ?: "Bank Salary Credit")
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary)
                }
                Column {
                    Text("Income & Auto-Salary", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Monthly recurring salary & income setup", color = EmeraldPrimary, fontSize = 11.sp)
                }
            }
        },
        bottomBar = bottomBar
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Monthly Income / Salary (₹)", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = salaryText,
                            onValueChange = { salaryText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Enter monthly amount (e.g. 65000)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = salarySource,
                            onValueChange = { salarySource = it },
                            label = { Text("Income Source / Employer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = paydayText,
                            onValueChange = {
                                val digits = it.filter { ch -> ch.isDigit() }.take(2)
                                paydayText = digits
                            },
                            label = { Text("Payday Date of Month (1 - 31)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto Monthly Salary Credit", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "Automatically reflect recurring monthly salary on Home dashboard",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = autoCreditEnabled,
                                onCheckedChange = { autoCreditEnabled = it }
                            )
                        }
                        Button(
                            onClick = {
                                val amt = salaryText.toFloatOrNull() ?: 0f
                                val day = (paydayText.toIntOrNull() ?: 1).coerceIn(1, 31)
                                prefs.edit()
                                    .putFloat("monthly_salary_amount", amt)
                                    .putInt("monthly_salary_day", day)
                                    .putBoolean("auto_salary_credit_enabled", autoCreditEnabled)
                                    .putString("monthly_salary_source", salarySource.ifBlank { "Bank Salary Credit" })
                                    .apply()
                                android.widget.Toast.makeText(
                                    context,
                                    "Income & Auto-Salary settings saved!",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Save Income Configuration", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CashWalletManagerScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("lifeos_wallet_prefs", android.content.Context.MODE_PRIVATE) }
    var cashBalance by remember { mutableIntStateOf(prefs.getFloat("cash_wallet_balance", 0f).toInt()) }
    var adjustAmountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var logEntries by remember {
        mutableStateOf(
            prefs.getString("cash_wallet_log", "")?.split("||")?.filter { it.isNotBlank() } ?: emptyList()
        )
    }

    fun persistCash(newBal: Int, entryLine: String) {
        val updatedLogs = (listOf(entryLine) + logEntries).take(20)
        cashBalance = newBal
        logEntries = updatedLogs
        prefs.edit()
            .putFloat("cash_wallet_balance", newBal.toFloat())
            .putString("cash_wallet_log", updatedLogs.joinToString("||"))
            .apply()
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary)
                }
                Column {
                    Text("Cash Wallet Manager", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Real-time physical cash in hand tracker", color = EmeraldPrimary, fontSize = 11.sp)
                }
            }
        },
        bottomBar = bottomBar
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF102A22),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Live Physical Cash in Hand", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("₹$cashBalance", color = TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Update Cash Balance", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = adjustAmountText,
                            onValueChange = { adjustAmountText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Amount (₹)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Note (e.g. ATM Withdrawal / Petty Cash)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val amt = adjustAmountText.toIntOrNull() ?: 0
                                    if (amt > 0) {
                                        val label = noteText.ifBlank { "Cash Added" }
                                        persistCash(cashBalance + amt, "+₹$amt • $label")
                                        adjustAmountText = ""
                                        noteText = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("+ Add Cash", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val amt = adjustAmountText.toIntOrNull() ?: 0
                                    if (amt > 0) {
                                        val label = noteText.ifBlank { "Cash Spent / Withdrawn" }
                                        persistCash((cashBalance - amt).coerceAtLeast(0), "-₹$amt • $label")
                                        adjustAmountText = ""
                                        noteText = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("- Withdraw", color = DangerRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            if (logEntries.isNotEmpty()) {
                item {
                    Text("Recent Cash Movements", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                items(logEntries.size) { idx ->
                    val entry = logEntries[idx]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            entry,
                            color = TextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun CategoriesManagerScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lifeos_categories_prefs", android.content.Context.MODE_PRIVATE) }
    val defaultCats = listOf("EXPENSE", "INCOME", "UDHAR", "BILL", "REFUND", "WARRANTY", "MEDICINE", "EMI", "FUEL", "GROCERIES", "TRAVEL")
    val categories = remember {
        mutableStateListOf<String>().apply {
            val saved = prefs.getString("custom_cats", null)
            if (saved.isNullOrBlank()) addAll(defaultCats)
            else addAll(saved.split(",").filter { it.isNotBlank() })
        }
    }
    var newCat by remember { mutableStateOf("") }

    Scaffold(containerColor = BgDark, bottomBar = bottomBar) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back", color = EmeraldPrimary, fontWeight = FontWeight.Bold) }
                Text("Ledger Categories", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newCat,
                    onValueChange = { newCat = it },
                    placeholder = { Text("Add custom category...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val clean = newCat.trim().uppercase(java.util.Locale.getDefault())
                        if (clean.isNotBlank() && !categories.contains(clean)) {
                            categories.add(clean)
                            prefs.edit().putString("custom_cats", categories.joinToString(",")).apply()
                            newCat = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories.size) { idx ->
                    val cat = categories[idx]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cat, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (!defaultCats.contains(cat)) {
                                TextButton(onClick = {
                                    categories.remove(cat)
                                    prefs.edit().putString("custom_cats", categories.joinToString(",")).apply()
                                }) {
                                    Text("Remove", color = DangerRed, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FiftyLanguageSettingsScreen(
    onBack: () -> Unit,
    onSelectLanguage: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val allLangs = com.lifeos.vault.ui.guide.LocaleAndGuideManager.allLanguages
    val filtered = remember(query) {
        allLangs.filter {
            query.isBlank() || it.englishLabel.contains(query, true) || it.nativeLabel.contains(query, true)
        }
    }

    Scaffold(containerColor = BgDark, bottomBar = bottomBar) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back", color = EmeraldPrimary, fontWeight = FontWeight.Bold) }
                Text("50 Languages (LTR / RTL)", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search 50 languages (Hindi, Arabic, Urdu, Farsi...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered.size) { idx ->
                    val lang = filtered[idx]
                    Surface(
                        onClick = { onSelectLanguage() },
                        shape = RoundedCornerShape(12.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(lang.nativeLabel, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(lang.englishLabel, color = TextSecondary, fontSize = 12.sp)
                            }
                            if (lang.isRtl) {
                                Surface(shape = CircleShape, color = EmeraldBadgeBg) {
                                    Text("RTL", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun LockScreenVoiceControlScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lifeos_lock_voice_prefs", android.content.Context.MODE_PRIVATE) }
    var tileEnabled by remember { mutableStateOf(prefs.getBoolean("qs_tile_enabled", true)) }
    var lockNotifEnabled by remember { mutableStateOf(prefs.getBoolean("lock_notif_enabled", false)) }

    val dao = remember { com.lifeos.vault.data.db.AppDatabase.create(context).lifeOsDao() }
    val allRecords by dao.observeRecentRecords(150).collectAsState(initial = emptyList())
    val voiceEntries = remember(allRecords) {
        allRecords.filter {
            it.metadataJson.contains("VOICE", ignoreCase = true) || !it.encryptedVoiceProofPath.isNullOrBlank()
        }
    }

    fun updateLockScreenNotification(show: Boolean) {
        val nm = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (!show) {
            nm.cancel(7721)
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                android.app.NotificationChannel(
                    "lifeos_lock_voice",
                    "Lock-Screen Voice Capture",
                    android.app.NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val intent = android.content.Intent(context, com.lifeos.vault.ui.LockScreenDropBoxActivity::class.java).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("AUTO_VOICE", true)
        }
        val pi = android.app.PendingIntent.getActivity(
            context,
            7721,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val notif = androidx.core.app.NotificationCompat.Builder(context, "lifeos_lock_voice")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Voice Ledger Quick Capture")
            .setContentText("Tap to speak an expense or note offline from lock screen")
            .setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
        nm.notify(7721, notif)
    }

    Scaffold(containerColor = BgDark, bottomBar = bottomBar) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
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
                    Text("Lock-Screen & Voice Locker", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }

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
                                Text("Quick Settings Tile ('Voice Ledger')", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Swipe down notification shade on lock screen & tap Voice Ledger", color = TextSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = tileEnabled,
                                onCheckedChange = {
                                    tileEnabled = it
                                    prefs.edit().putBoolean("qs_tile_enabled", it).apply()
                                }
                            )
                        }

                        HorizontalDivider(color = CardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Persistent Lock-Screen Capture Bar", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Pin a public lock-screen tap-to-speak shortcut", color = TextSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = lockNotifEnabled,
                                onCheckedChange = {
                                    lockNotifEnabled = it
                                    prefs.edit().putBoolean("lock_notif_enabled", it).apply()
                                    updateLockScreenNotification(it)
                                }
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0E1714),
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Setup Tip: Pull down Android Quick Settings → Tap Edit (Pencil) → Drag 'Voice Ledger' tile to the top row for 1-tap lock-screen voice capture.",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Button(
                            onClick = {
                                val intent = android.content.Intent(context, com.lifeos.vault.ui.LockScreenDropBoxActivity::class.java).apply {
                                    putExtra("AUTO_VOICE", true)
                                }
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Test Lock-Screen Voice Capture Now", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Text("Voice-Captured Entries (${voiceEntries.size})", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            if (voiceEntries.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No voice entries yet. Tap Voice Entry in Scan or use the Voice Ledger Quick Settings tile.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(voiceEntries.size) { idx ->
                    val item = voiceEntries[idx]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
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
                                Text(item.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("${item.moduleType} • ${item.paymentMode}", color = TextSecondary, fontSize = 11.sp)
                            }
                            Text("₹${item.amount.toInt()}", color = EmeraldPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}
