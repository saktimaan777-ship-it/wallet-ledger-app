package com.lifeos.vault

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.lifeos.vault.data.ocr.PaymentModeDetector
import java.io.File


import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.lifeos.vault.data.ai.OfflineAiQaEngine
import com.lifeos.vault.data.backup.EncryptedBackupManager
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.OrderItemEntity
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.data.export.ExportFormat
import com.lifeos.vault.data.export.LedgerExporter
import com.lifeos.vault.data.ocr.OcrReceiptAnalyzer
import com.lifeos.vault.ui.LockScreenDropBoxActivity
import com.lifeos.vault.ui.guide.LocaleAndGuideManager
import com.lifeos.vault.ui.guide.SmartGuideInfo
import com.lifeos.vault.ui.security.AppLockHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings

class MainActivity : FragmentActivity() {
    private var sharedIncomingUri by mutableStateOf<Uri?>(null)
    private var sharedIncomingText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleIncomingShareIntent(intent)
        val appContainer = (application as LifeOsApplication).container
        val fastSnap = appContainer.snapshotStore.readSnapshot("en")

        com.lifeos.vault.ui.theme.ThemePreferences.load(this)
        setContent {
            val dynamicColors = com.lifeos.vault.ui.theme.ThemePreferences.buildColorScheme(
                com.lifeos.vault.ui.theme.ThemePreferences.currentHue,
                com.lifeos.vault.ui.theme.ThemePreferences.surfaceMode
            )
            val savedLangTag = remember {
                getSharedPreferences("lifeos_prefs", MODE_PRIVATE).getString("app_lang", "en") ?: "en"
            }
            val layoutDir = if (com.lifeos.vault.ui.guide.LocaleAndGuideManager.isRtlLanguage(savedLangTag)) {
                androidx.compose.ui.unit.LayoutDirection.Rtl
            } else {
                androidx.compose.ui.unit.LayoutDirection.Ltr
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides layoutDir
            ) {
            MaterialTheme(colorScheme = dynamicColors) {
                var isUnlocked by rememberSaveable { mutableStateOf(!fastSnap.appLockEnabled) }
                var authError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(fastSnap.appLockEnabled) {
                    if (fastSnap.appLockEnabled && !isUnlocked) {
                        AppLockHelper.authenticate(
                            activity = this@MainActivity,
                            title = "Wallet Ledger Locked",
                            subtitle = "Use Fingerprint, Face, or Device PIN/Password",
                            onSuccess = { isUnlocked = true },
                            onFailure = { err -> authError = err }
                        )
                    }
                }

                if (!isUnlocked) {
                    AppLockGateScreen(
                        errorMessage = authError,
                        onRetryUnlock = {
                            AppLockHelper.authenticate(
                                activity = this@MainActivity,
                                title = "Wallet Ledger Locked",
                                subtitle = "Use Fingerprint, Face, or Device PIN/Password",
                                onSuccess = { authError = null; isUnlocked = true },
                                onFailure = { err -> authError = err }
                            )
                        }
                    )
                } else {
                    WalletLedgerMainShell(
                        activity = this@MainActivity,
                        initialSnapshot = fastSnap,
                        incomingUri = sharedIncomingUri,
                        incomingText = sharedIncomingText,
                        onConsumeIncoming = { sharedIncomingUri = null; sharedIncomingText = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) sharedIncomingUri = uri
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedIncomingText = it }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                uris?.firstOrNull()?.let { sharedIncomingUri = it }
            }
        }
    }
}

@Composable
private fun AppLockGateScreen(errorMessage: String?, onRetryUnlock: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0D0F12)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Fingerprint, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Wallet Ledger Locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMessage ?: "Verify with Fingerprint, Face, or Mobile Password", color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onRetryUnlock) { Text("Unlock Ledger") }
        }
    }
}

@Composable
private fun WalletLedgerMainShell(
    activity: FragmentActivity,
    initialSnapshot: com.lifeos.vault.data.security.DashboardFastSnapshot,
    incomingUri: Uri?,
    incomingText: String?,
    onConsumeIncoming: () -> Unit
) {
    val context = LocalContext.current
    val container = (context.applicationContext as LifeOsApplication).container
    val scope = rememberCoroutineScope()
    val currentYearMonth = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM")) }

    val liveSummary by container.dao.observeMonthlySummary(currentYearMonth).collectAsState(
        initial = MonthlySummaryEntity(
            yearMonth = currentYearMonth,
            totalSpend = initialSnapshot.totalSpend,
            totalIncome = initialSnapshot.totalIncome,
            cashBalance = initialSnapshot.cashBalance,
            pendingUdhar = initialSnapshot.pendingUdhar,
            pendingRefunds = initialSnapshot.pendingRefunds
        )
    )
    val recentRecords by container.dao.observeRecentRecords(150).collectAsState(initial = emptyList())
    val expiringThreshold = remember { System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000 }
    val expiringRecords by container.dao.observeExpiringSoon(expiringThreshold).collectAsState(initial = emptyList())

    LaunchedEffect(liveSummary) {
        liveSummary?.let {
            container.snapshotStore.writeSummarySnapshot(it.totalSpend, it.totalIncome, it.cashBalance, it.pendingUdhar, it.pendingRefunds)
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedLangTag by rememberSaveable { mutableStateOf(initialSnapshot.selectedLanguageTag) }
    var appLockEnabled by rememberSaveable { mutableStateOf(initialSnapshot.appLockEnabled) }
    var activeGuide by remember { mutableStateOf<SmartGuideInfo?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showPostGalleryDeleteDialog by remember { mutableStateOf(false) }

    val ui = remember(selectedLangTag) { LocaleAndGuideManager.strings(selectedLangTag) }
    val layoutDir = if (LocaleAndGuideManager.isRtlLanguage(selectedLangTag)) LayoutDirection.Rtl else LayoutDirection.Ltr

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    LaunchedEffect(selectedLangTag) {
        delay(600L)
        runCatching {
            if (ttsEngine == null) {
                ttsEngine = TextToSpeech(context.applicationContext) { st ->
                    if (st == TextToSpeech.SUCCESS) runCatching { ttsEngine?.language = LocaleAndGuideManager.getTtsLocale(selectedLangTag) }
                }
            } else {
                ttsEngine?.language = LocaleAndGuideManager.getTtsLocale(selectedLangTag)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { ttsEngine?.stop(); ttsEngine?.shutdown() } } }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ocr = OcrReceiptAnalyzer.analyzeImageUri(context, uri)
                val dupCount = container.dao.countDuplicateInvoice("%${ocr.title.take(18)}%")
                val encryptedPair = container.cryptoProvider.encryptImageUriToVault(uri)
                container.dao.insertRecordWithAtomicSummary(
                    RecordEntity(
                        moduleType = ocr.moduleType,
                        status = ocr.status,
                        title = if (dupCount > 0 && ocr.isFinancialBill) "${ocr.title} [Possible Duplicate]" else ocr.title,
                        merchantOrPerson = ocr.merchant,
                        amount = ocr.detectedAmount,
                        encryptedFilePath = encryptedPair.fullEncryptedPath,
                        encryptedThumbPath = encryptedPair.thumbEncryptedPath,
                        metadataJson = "{\"ocrBill\":${ocr.isFinancialBill},\"dupCheck\":$dupCount}"
                    )
                )
                val msg = if (ocr.isFinancialBill) "Verified Bill (INR ${ocr.detectedAmount})" else "Saved as Encrypted Vault Document (UNVERIFIED)"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                showPostGalleryDeleteDialog = true
            }
        }
    }

    LaunchedEffect(incomingUri, incomingText) {
        if (incomingUri != null) {
            val ocr = OcrReceiptAnalyzer.analyzeImageUri(context, incomingUri)
            val encryptedPair = container.cryptoProvider.encryptImageUriToVault(incomingUri)
            container.dao.insertRecordWithAtomicSummary(
                RecordEntity(
                    moduleType = ocr.moduleType,
                    status = ocr.status,
                    title = ocr.title,
                    merchantOrPerson = "Share Sheet",
                    amount = ocr.detectedAmount,
                    encryptedFilePath = encryptedPair.fullEncryptedPath,
                    encryptedThumbPath = encryptedPair.thumbEncryptedPath
                )
            )
            onConsumeIncoming()
        } else if (!incomingText.isNullOrBlank()) {
            container.dao.insertRecordWithAtomicSummary(
                RecordEntity(moduleType = "EXPENSE", title = incomingText.take(60), merchantOrPerson = "Shared Note", amount = 0.0)
            )
            onConsumeIncoming()
        }
    }

    fun triggerExport(format: ExportFormat) {
        val currentSum = liveSummary ?: MonthlySummaryEntity(currentYearMonth)
        val resultMsg = LedgerExporter.exportAndShare(context, format, currentSum, recentRecords)
        Toast.makeText(context, resultMsg, Toast.LENGTH_LONG).show()
    }

    val avatarFile = remember { File(context.filesDir, "profile_avatar.jpg") }
    var avatarTick by remember { mutableStateOf(0) }
    val profileBitmap = remember(avatarTick) {
        if (avatarFile.exists()) runCatching { BitmapFactory.decodeFile(avatarFile.absolutePath)?.asImageBitmap() }.getOrNull() else null
    }
    val profilePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    avatarFile.outputStream().use { output -> input.copyTo(output) }
                }
                avatarTick++
                Toast.makeText(context, "Profile photo updated!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val tabHistory = remember { mutableStateListOf<Int>() }
    var entriesFilter by remember { mutableStateOf("All") }
        var settingsInitialRoute by remember { mutableStateOf(com.lifeos.vault.ui.settings.SettingsRoute.MAIN) }
        var settingsRouteNonce by remember { mutableIntStateOf(0) }
    var prefillCategory by remember { mutableStateOf("EXPENSE") }
    var prefillPayMode by remember { mutableStateOf("AUTO") }
    var prefillTitle by remember { mutableStateOf("") }
    var prefillAmount by remember { mutableStateOf("") }
    var prefillExpiryDays by remember { mutableStateOf("") }
    var prefillItems by remember { mutableStateOf("") }
    var prefillTaxDeductible by remember { mutableStateOf(false) }
    var scanDoubtBanner by remember { mutableStateOf<String?>(null) }

    fun navigateToTab(target: Int, filter: String = "All") {
        if (target == 1) entriesFilter = filter
        if (selectedTab != target) {
            tabHistory.add(selectedTab)
            selectedTab = target
        }
    }

    BackHandler(enabled = selectedTab != 0 || tabHistory.isNotEmpty()) {
        if (tabHistory.isNotEmpty()) {
            selectedTab = tabHistory.removeAt(tabHistory.lastIndex)
        } else {
            selectedTab = 0
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF14352B))
                                    .clickable {
                                        profilePickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (profileBitmap != null) {
                                    Image(
                                        bitmap = profileBitmap,
                                        contentDescription = "Profile Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Security, "Add Photo", tint = Color(0xFF34D399), modifier = Modifier.size(20.dp))
                                }
                            }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Wallet Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("AES-256 Offline • 27 Modules", style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showLanguageDialog = true }) {
                            Icon(Icons.Rounded.Language, "Language", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(selectedLangTag.uppercase(Locale.ROOT))
                        }
                        IconButton(onClick = { activeGuide = LocaleAndGuideManager.getGuide("offline_core", selectedLangTag) }) {
                            Icon(Icons.Rounded.HelpOutline, "Guide")
                        }
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { context.startActivity(Intent(context, LockScreenDropBoxActivity::class.java)) },
                    containerColor = Color(0xFF38BDF8),
                    contentColor = Color.Black
                ) { Icon(Icons.Rounded.Mic, "Gesture Pad") }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = androidx.compose.ui.graphics.Color(0xFF0E1512),
                    contentColor = androidx.compose.ui.graphics.Color(0xFF10B981)
                ) {
                    val navItems = listOf(
                        Triple(0, "Home", Icons.Default.Home),
                        Triple(1, "Entries", Icons.Default.Menu),
                        Triple(2, "Scan", Icons.Default.Add),
                        Triple(3, "Alerts", Icons.Default.Notifications),
                        Triple(4, "Settings", Icons.Default.Settings)
                    )
                    navItems.forEach { (idx, label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == idx,
                            onClick = { navigateToTab(idx, "All") },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = androidx.compose.ui.graphics.Color(0xFF10B981),
                                selectedTextColor = androidx.compose.ui.graphics.Color(0xFF10B981),
                                indicatorColor = androidx.compose.ui.graphics.Color(0xFF14352B),
                                unselectedIconColor = androidx.compose.ui.graphics.Color(0xFF9CA3AF),
                                unselectedTextColor = androidx.compose.ui.graphics.Color(0xFF9CA3AF)
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            when (selectedTab) {
                0 -> com.lifeos.vault.ui.home.LedgerHomeScreen(
                    padding = innerPadding,
                    summary = liveSummary ?: MonthlySummaryEntity(currentYearMonth),
                    records = recentRecords,
                    expiringCount = expiringRecords.size,
                    onPickBillPhoto = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onQuickAddEntry = { showQuickAddDialog = true },
                    onAskAi = { q -> kotlinx.coroutines.runBlocking { OfflineAiQaEngine.answerQuery(q, liveSummary ?: MonthlySummaryEntity(currentYearMonth), recentRecords, container.dao) } },
                    onOpenScanner = { navigateToTab(2) },
                            onOpenEntries = { filter -> navigateToTab(1, filter) },
                            onOpenIncomeSettings = {
                                settingsInitialRoute = com.lifeos.vault.ui.settings.SettingsRoute.INCOME_SALARY
                                settingsRouteNonce += 1
                                navigateToTab(4)
                            },
                            onOpenCashWallet = {
                                settingsInitialRoute = com.lifeos.vault.ui.settings.SettingsRoute.CASH_WALLET
                                settingsRouteNonce += 1
                                navigateToTab(4)
                            }
                )
                1 -> com.lifeos.vault.ui.entries.AllSavedEntriesScreen(
                    padding = innerPadding,
                    records = recentRecords,
                    onPickBillPhoto = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onExport = { triggerExport(it) },
                    onShareRecord = { rec -> EncryptedBackupManager.dispatchReminderShare(context, rec) },
                            initialFilter = entriesFilter
                )
                2 -> com.lifeos.vault.ui.scanner.SmartCaptureScreen(
                    padding = innerPadding,
                    onPickBillPhoto = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onQuickAddEntry = { context.startActivity(android.content.Intent(context, com.lifeos.vault.ui.LockScreenDropBoxActivity::class.java).putExtra("AUTO_VOICE", true)) },
                    onOpenLockScreenVoice = { context.startActivity(Intent(context, LockScreenDropBoxActivity::class.java)) }
                )
                3 -> com.lifeos.vault.ui.alerts.AlertsScreen(
                    padding = innerPadding,
                    records = recentRecords,
                    expiringRecords = expiringRecords,
                    onOpenSettings = { selectedTab = 4 },
                    onShareRecord = { rec -> EncryptedBackupManager.dispatchReminderShare(context, rec) }
                )
                4 -> SettingsAndSecurityTabScreen(
                        initialRoute = settingsInitialRoute,
                        routeNonce = settingsRouteNonce,
                        onBackToHome = {
                            settingsInitialRoute = com.lifeos.vault.ui.settings.SettingsRoute.MAIN
                            navigateToTab(0)
                        },
                    padding = innerPadding,
                    ui = ui,
                    appLockEnabled = appLockEnabled,
                    cryptoLabel = container.cryptoProvider.getEncryptionAlgorithmLabel(),
                    onToggleAppLock = { desired ->
                        if (desired && !AppLockHelper.canAuthenticate(activity)) activeGuide = LocaleAndGuideManager.getGuide("app_lock", selectedLangTag)
                        else { appLockEnabled = desired; container.snapshotStore.setAppLockEnabled(desired) }
                    },
                    onOpenLanguagePicker = { showLanguageDialog = true },
                    onExport = { triggerExport(it) },
                    onCreatePrivateBackup = {
                        val msg = EncryptedBackupManager.createPrivateEncryptedArchive(context, recentRecords)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    },
                    onShowGuide = { activeGuide = LocaleAndGuideManager.getGuide(it, selectedLangTag) }
                )
            }
        }

        activeGuide?.let { guide ->
            ModalBottomSheet(onDismissRequest = { activeGuide = null }) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(guide.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { runCatching { ttsEngine?.speak("${guide.title}. ${guide.whatItDoes} ${guide.limitAndRule}", TextToSpeech.QUEUE_FLUSH, null, "guide_tts") } }) {
                            Icon(Icons.Rounded.VolumeUp, "Speak", tint = Color(0xFF38BDF8))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("1. What it does:", fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                    Text(guide.whatItDoes)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("2. What it needs:", fontWeight = FontWeight.SemiBold, color = Color(0xFF34D399))
                    Text(guide.whatItNeeds)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("3. Limits & Rules:", fontWeight = FontWeight.SemiBold, color = Color(0xFFFBBF24))
                    Text(guide.limitAndRule)
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        if (showLanguageDialog) {
            AlertDialog(
                onDismissRequest = { showLanguageDialog = false },
                title = { Text("Select Language (10 Global + Hinglish)") },
                text = {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LocaleAndGuideManager.allLanguages) { opt ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedLangTag = opt.tag
                                    container.snapshotStore.setSelectedLanguageTag(opt.tag)
                                    showLanguageDialog = false
                                },
                                colors = CardDefaults.cardColors(containerColor = if (selectedLangTag == opt.tag) Color(0xFF1E293B) else Color(0xFF161A20))
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(opt.nativeLabel, fontWeight = FontWeight.Bold)
                                    Text(opt.englishLabel + if (opt.isRtl) " (RTL)" else "", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
            )
        }

        if (showQuickAddDialog) {
                val allModules = remember { listOf("EXPENSE", "INCOME", "BILL", "UDHAR", "MEDICINE", "FUEL", "ATTENDANCE", "VOUCHER", "EMI", "GULLAK", "ID_CARD") }
                val payModes = remember { listOf("AUTO", "UPI", "BANK", "CASH", "CARD") }
                var entryType by remember { mutableStateOf(prefillCategory) }
                var payMode by remember { mutableStateOf(prefillPayMode) }
                var titleInput by remember { mutableStateOf(prefillTitle) }
                var amountInput by remember { mutableStateOf(prefillAmount) }
                var expiryDaysInput by remember { mutableStateOf(prefillExpiryDays) }
                var itemBreakdownInput by remember { mutableStateOf(prefillItems) }
                var isTaxDeductible by remember { mutableStateOf(prefillTaxDeductible) }
                var catExpanded by remember { mutableStateOf(false) }
                var pmExpanded by remember { mutableStateOf(false) }

                val aiPredictedMode = PaymentModeDetector.detectPaymentMode("$titleInput $itemBreakdownInput", fallback = "UPI")
                val effectivePayMode = if (payMode == "AUTO") aiPredictedMode else payMode

                AlertDialog(
                    onDismissRequest = { showQuickAddDialog = false; scanDoubtBanner = null },
                    containerColor = Color(0xFF0E1B16),
                    shape = RoundedCornerShape(24.dp),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF10B981), modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(ui.addEntry, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            scanDoubtBanner?.let { banner ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF1E293B),
                                    border = BorderStroke(1.dp, Color(0xFFFBBF24))
                                ) {
                                    Text(
                                        text = banner,
                                        color = Color(0xFFFBBF24),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            // Row 1: Entry Category Dropdown
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = entryType,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Entry Category", color = Color(0xFF9CA3AF)) },
                                    trailingIcon = {
                                        IconButton(onClick = { catExpanded = !catExpanded }) {
                                            Icon(Icons.Default.ArrowDropDown, "Select Category", tint = Color(0xFF10B981))
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DropdownMenu(
                                    expanded = catExpanded,
                                    onDismissRequest = { catExpanded = false }
                                ) {
                                    allModules.forEach { mod ->
                                        DropdownMenuItem(
                                            text = { Text(mod, fontWeight = if (mod == entryType) FontWeight.Bold else FontWeight.Normal) },
                                            onClick = {
                                                entryType = mod
                                                catExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Row 2: Payment Mode Dropdown (AI Auto-Detect + Manual Override)
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = if (payMode == "AUTO") "AI Auto-Detect ($aiPredictedMode)" else payMode,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Payment Mode (AI)", color = Color(0xFF10B981)) },
                                    trailingIcon = {
                                        IconButton(onClick = { pmExpanded = !pmExpanded }) {
                                            Icon(Icons.Default.ArrowDropDown, "Select Payment Mode", tint = Color(0xFF10B981))
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DropdownMenu(
                                    expanded = pmExpanded,
                                    onDismissRequest = { pmExpanded = false }
                                ) {
                                    payModes.forEach { pm ->
                                        val label = if (pm == "AUTO") "AI Auto-Detect ($aiPredictedMode)" else pm
                                        DropdownMenuItem(
                                            text = { Text(label, fontWeight = if (pm == payMode) FontWeight.Bold else FontWeight.Normal) },
                                            onClick = {
                                                payMode = pm
                                                pmExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                label = { Text("Title / Merchant / Person") },
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Amount (INR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = expiryDaysInput,
                                onValueChange = { expiryDaysInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Expiry / Due in Days (Optional)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = itemBreakdownInput,
                                onValueChange = { itemBreakdownInput = it },
                                label = { Text("Order Items (e.g. Shoes:1250, Socks:250)") },
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = isTaxDeductible,
                                    onCheckedChange = { isTaxDeductible = it },
                                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981))
                                )
                                Text("Tax-Deductible / Reimbursement", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE5E7EB))
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val amt = amountInput.toDoubleOrNull() ?: 0.0
                                val expDays = expiryDaysInput.toLongOrNull()
                                val expTs = expDays?.let { System.currentTimeMillis() + it * 24L * 60 * 60 * 1000 }
                                val parsedItems = itemBreakdownInput.split(",").mapNotNull { token ->
                                    val parts = token.split(":")
                                    if (parts.size == 2) {
                                        val p = parts[1].trim().toDoubleOrNull()
                                        if (p != null) OrderItemEntity(parentRecordId = 0L, itemName = parts[0].trim(), unitPrice = p) else null
                                    } else null
                                }
                                scope.launch {
                                    if (titleInput.lowercase().contains("refund") && amt > 0.0) {
                                        val matched = container.dao.findMatchingOrderItemsForRefund(amt)
                                        matched.firstOrNull()?.let { container.dao.updateOrderItemStatus(it.id, "REFUNDED") }
                                    }
                                    container.dao.insertRecordWithAtomicSummary(
                                        record = RecordEntity(
                                            moduleType = entryType,
                                            title = titleInput.trim().ifBlank { entryType },
                                            merchantOrPerson = "Ledger Entry",
                                            amount = amt,
                                            paymentMode = effectivePayMode,
                                            expiryOrDueTimestamp = expTs,
                                            isTaxDeductible = isTaxDeductible,
                                            status = if (entryType == "UDHAR") "PENDING_UDHAR" else "SETTLED"
                                        ),
                                        items = parsedItems
                                    )
                                    scanDoubtBanner = null
                                    showQuickAddDialog = false
                                }
                            }
                        ) { Text("Save Entry", fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showQuickAddDialog = false; scanDoubtBanner = null }) {
                            Text("Cancel", color = Color(0xFF9CA3AF))
                        }
                    }
                )
            }

        if (showPostGalleryDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showPostGalleryDeleteDialog = false },
                title = { Text("Encrypted Copy Saved") },
                text = { Text("Your file is locked inside private AES-256 storage. You may now delete the unencrypted original copy from your Gallery.") },
                confirmButton = { Button(onClick = { showPostGalleryDeleteDialog = false }) { Text("OK") } }
            )
        }
    }
}

@Composable
private fun HomeTabScreen(
    padding: PaddingValues,
    ui: com.lifeos.vault.ui.guide.UiStrings,
    summary: MonthlySummaryEntity,
    records: List<RecordEntity>,
    expiringCount: Int,
    onPickBillPhoto: () -> Unit,
    onQuickAddEntry: () -> Unit,
    onAskAi: suspend (String) -> String,
    onShareRecord: (RecordEntity) -> Unit,
    onShowGuide: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var aiQuestion by remember { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("${ui.thisMonth} (${summary.yearMonth})", style = MaterialTheme.typography.labelLarge, color = Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("${ui.spend}: ₹${summary.totalSpend.toInt()} • ${ui.income}: ₹${summary.totalIncome.toInt()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${ui.cash}: ₹${summary.cashBalance.toInt()} | ${ui.credit}: ₹${summary.pendingUdhar.toInt()}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF34D399))
                    if (expiringCount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${ui.expiringSoon}: $expiringCount", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFBBF24))
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onPickBillPhoto, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PhotoLibrary, null); Spacer(modifier = Modifier.width(6.dp)); Text(ui.scanPhoto)
                }
                IconButton(onClick = { onShowGuide("photo_import") }) { Icon(Icons.Rounded.HelpOutline, "Help") }
                OutlinedButton(onClick = onQuickAddEntry, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, null); Spacer(modifier = Modifier.width(6.dp)); Text(ui.addEntry)
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = aiQuestion,
                    onValueChange = { aiQuestion = it },
                    placeholder = { Text(ui.askLedgerHint, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(onClick = { scope.launch { aiAnswer = onAskAi(aiQuestion) } }) {
                    Icon(Icons.Rounded.Search, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(ui.askBtn)
                }
            }
            if (aiAnswer.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))) {
                    Text(aiAnswer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = Color(0xFF38BDF8))
                }
            }
        }
        item {
            Text("${ui.recentRecords} (${records.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8))
        }
        items(records) { rec ->
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, fontWeight = FontWeight.SemiBold)
                        Text("${rec.moduleType} • ${rec.paymentMode} • ${rec.status} • ${timeFmt.format(Date(rec.timestamp))}", style = MaterialTheme.typography.labelSmall, color = if (rec.status == "UNVERIFIED") Color(0xFFFBBF24) else Color(0xFF94A3B8))
                    }
                    Text("₹${rec.amount.toInt()}", fontWeight = FontWeight.Bold, color = if (rec.moduleType == "INCOME") Color(0xFF34D399) else Color(0xFFF1F5F9))
                    IconButton(onClick = { onShareRecord(rec) }) {
                        Icon(Icons.Rounded.Share, "Share Reminder", modifier = Modifier.size(18.dp), tint = Color(0xFF38BDF8))
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceGestureTabScreen(padding: PaddingValues, ui: com.lifeos.vault.ui.guide.UiStrings, onOpenGesturePad: () -> Unit, onShowGuide: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Lock-Screen Gesture & Write-Only Drop-Box", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Draw €, e (Expense), # (Bill), or log quick entries with hardware ACK beep and spoken confirmation.", color = Color(0xFF94A3B8))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenGesturePad) { Text(ui.gesture) }
            OutlinedButton(onClick = onShowGuide) { Text("Rules") }
        }
    }
}

@Composable
private fun VaultTabScreen(padding: PaddingValues, ui: com.lifeos.vault.ui.guide.UiStrings, records: List<RecordEntity>, onImportPhoto: () -> Unit, onExport: (ExportFormat) -> Unit) {
    val mediaRecords = records.filter { it.encryptedFilePath != null }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(ui.vault, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImportPhoto) { Text(ui.scanPhoto) }
                OutlinedButton(onClick = { onExport(ExportFormat.PDF) }) { Text("PDF") }
            }
        }
        items(mediaRecords) { item ->
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(item.title, fontWeight = FontWeight.SemiBold)
                    Text("${item.moduleType} • ${item.status} • INR ${item.amount.toInt()}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
            }
        }
    }
}

@Composable
private fun SettingsAndSecurityTabScreen(
    initialRoute: com.lifeos.vault.ui.settings.SettingsRoute = com.lifeos.vault.ui.settings.SettingsRoute.MAIN,
    routeNonce: Int = 0,
    onBackToHome: () -> Unit = {},
    padding: PaddingValues,
    ui: com.lifeos.vault.ui.guide.UiStrings,
    appLockEnabled: Boolean,
    cryptoLabel: String,
    onToggleAppLock: (Boolean) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onCreatePrivateBackup: () -> Unit,
    onShowGuide: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxSize()
            .padding(bottom = padding.calculateBottomPadding())
    ) {
        com.lifeos.vault.ui.settings.SettingsFlowHost(
                    initialRoute = initialRoute,
                    routeNonce = routeNonce,
                    onBackToHome = onBackToHome,
            appLockEnabled = appLockEnabled,
            cryptoLabel = cryptoLabel,
            onToggleAppLock = onToggleAppLock,
            onExport = onExport,
            onCreatePrivateBackup = onCreatePrivateBackup,
            onOpenLanguagePicker = onOpenLanguagePicker,
            onWipeAllData = {
                scope.launch {
                    com.lifeos.vault.data.db.AppDatabase.create(context).clearAllTables()
                    android.widget.Toast.makeText(context, "All local vault data wiped!", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            bottomBar = {}
        )
                }
}
}
