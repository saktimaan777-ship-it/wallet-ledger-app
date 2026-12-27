package com.lifeos.vault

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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.lifeos.vault.data.db.MonthlySummaryEntity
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

class MainActivity : FragmentActivity() {
    private var sharedIncomingUri by mutableStateOf<Uri?>(null)
    private var sharedIncomingText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleIncomingShareIntent(intent)
        val appContainer = (application as LifeOsApplication).container
        val fastSnap = appContainer.snapshotStore.readSnapshot("en")

        setContent {
            val darkColors = darkColorScheme(
                primary = Color(0xFF38BDF8),
                secondary = Color(0xFF34D399),
                background = Color(0xFF0D0F12),
                surface = Color(0xFF161A20),
                onBackground = Color(0xFFF1F5F9),
                onSurface = Color(0xFFF1F5F9)
            )
            MaterialTheme(colorScheme = darkColors) {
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
    val recentRecords by container.dao.observeRecentRecords(100).collectAsState(initial = emptyList())

    LaunchedEffect(liveSummary) {
        liveSummary?.let {
            container.snapshotStore.writeSummarySnapshot(it.totalSpend, it.totalIncome, it.cashBalance, it.pendingUdhar, it.pendingRefunds)
        }
    }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    LaunchedEffect(Unit) {
        delay(1000L)
        runCatching {
            ttsEngine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) runCatching { ttsEngine?.language = Locale.ENGLISH }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { ttsEngine?.stop(); ttsEngine?.shutdown() } } }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedLangTag by rememberSaveable { mutableStateOf(initialSnapshot.selectedLanguageTag) }
    var appLockEnabled by rememberSaveable { mutableStateOf(initialSnapshot.appLockEnabled) }
    var activeGuide by remember { mutableStateOf<SmartGuideInfo?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showPostGalleryDeleteDialog by remember { mutableStateOf(false) }

    val isHindi = selectedLangTag == "hi"
    val isHinglish = selectedLangTag == "hi-Latn"

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ocr = OcrReceiptAnalyzer.analyzeImageUri(context, uri)
                val encryptedPair = container.cryptoProvider.encryptImageUriToVault(uri)
                container.dao.insertRecordWithAtomicSummary(
                    RecordEntity(
                        moduleType = ocr.moduleType,
                        status = ocr.status,
                        title = ocr.title,
                        merchantOrPerson = ocr.merchant,
                        amount = ocr.detectedAmount,
                        encryptedFilePath = encryptedPair.fullEncryptedPath,
                        encryptedThumbPath = encryptedPair.thumbEncryptedPath,
                        metadataJson = "{\"ocrBill\":${ocr.isFinancialBill}}"
                    )
                )
                val msg = if (ocr.isFinancialBill) "Verified Bill detected (INR ${ocr.detectedAmount})" else "Saved as Encrypted Vault Document (Not a bill)"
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

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, null, tint = Color(0xFF34D399), modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Wallet Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("AES-256 Offline • Zero-Server", style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showLanguageDialog = true }) {
                        Icon(Icons.Rounded.Language, "Language", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(when (selectedLangTag) { "hi" -> "हिन्दी"; "hi-Latn" -> "Hinglish"; else -> "EN" })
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
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text(if (isHindi) "होम" else "Home") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Rounded.Mic, null) }, label = { Text(if (isHindi) "जेस्चर" else "Gesture") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Rounded.AccountBalanceWallet, null) }, label = { Text(if (isHindi) "तिजोरी" else "Vault") })
                NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Rounded.Assessment, null) }, label = { Text(if (isHindi) "सेटिंग्स" else "Settings") })
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> HomeTabScreen(innerPadding, selectedLangTag, liveSummary ?: MonthlySummaryEntity(currentYearMonth), recentRecords,
                { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                { showQuickAddDialog = true },
                { activeGuide = LocaleAndGuideManager.getGuide(it, selectedLangTag) }
            )
            1 -> VoiceGestureTabScreen(innerPadding, selectedLangTag,
                { context.startActivity(Intent(context, LockScreenDropBoxActivity::class.java)) },
                { activeGuide = LocaleAndGuideManager.getGuide("lock_voice", selectedLangTag) }
            )
            2 -> VaultTabScreen(innerPadding, selectedLangTag, recentRecords,
                { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                { triggerExport(it) }
            )
            3 -> SettingsAndSecurityTabScreen(innerPadding, selectedLangTag, appLockEnabled, container.cryptoProvider.getEncryptionAlgorithmLabel(),
                { desired ->
                    if (desired && !AppLockHelper.canAuthenticate(activity)) activeGuide = LocaleAndGuideManager.getGuide("app_lock", selectedLangTag)
                    else { appLockEnabled = desired; container.snapshotStore.setAppLockEnabled(desired) }
                },
                { showLanguageDialog = true },
                { triggerExport(it) },
                { activeGuide = LocaleAndGuideManager.getGuide(it, selectedLangTag) }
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
                Text(when { isHindi -> "1. यह क्या करता है:"; isHinglish -> "1. Kya Hoga:"; else -> "1. What it does:" }, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                Text(guide.whatItDoes)
                Spacer(modifier = Modifier.height(8.dp))
                Text(when { isHindi -> "2. इसके लिए क्या चाहिए:"; isHinglish -> "2. Kya Chahiye:"; else -> "2. What it needs:" }, fontWeight = FontWeight.SemiBold, color = Color(0xFF34D399))
                Text(guide.whatItNeeds)
                Spacer(modifier = Modifier.height(8.dp))
                Text(when { isHindi -> "3. सीमा और नियम:"; isHinglish -> "3. Limit aur Niyam:"; else -> "3. Limits & Rules:" }, fontWeight = FontWeight.SemiBold, color = Color(0xFFFBBF24))
                Text(guide.limitAndRule)
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showLanguageDialog) {
        val options = remember { listOf(Triple("en", "English", "Pure English Interface"), Triple("hi", "हिन्दी (Hindi)", "संपूर्ण हिन्दी इंटरफ़ेस"), Triple("hi-Latn", "Hinglish", "Hindi + English Mix")) }
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select Language / भाषा चुनें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (tag, label, sub) ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { selectedLangTag = tag; container.snapshotStore.setSelectedLanguageTag(tag); showLanguageDialog = false },
                            colors = CardDefaults.cardColors(containerColor = if (selectedLangTag == tag) Color(0xFF1E293B) else Color(0xFF161A20))
                        ) { Column(modifier = Modifier.padding(12.dp)) { Text(label, fontWeight = FontWeight.Bold); Text(sub, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8)) } }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showQuickAddDialog) {
        var entryType by remember { mutableStateOf("EXPENSE") }
        var titleInput by remember { mutableStateOf("") }
        var amountInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickAddDialog = false },
            title = { Text(if (isHindi) "नया लेन-देन जोड़ें" else "Add Ledger Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("EXPENSE", "INCOME", "UDHAR").forEach { type ->
                            FilterChip(selected = entryType == type, onClick = { entryType = type }, label = { Text(if (type == "UDHAR") "CREDIT" else type) })
                        }
                    }
                    OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, label = { Text(if (isHindi) "विवरण" else "Description") }, singleLine = true)
                    OutlinedTextField(value = amountInput, onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text(if (isHindi) "राशि (₹)" else "Amount (INR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountInput.toDoubleOrNull() ?: 0.0
                    scope.launch {
                        container.dao.insertRecordWithAtomicSummary(RecordEntity(moduleType = entryType, title = titleInput.trim().ifBlank { entryType }, merchantOrPerson = "Manual Entry", amount = amt, status = if (entryType == "UDHAR") "PENDING_UDHAR" else "SETTLED"))
                        showQuickAddDialog = false
                    }
                }) { Text(if (isHindi) "सुरक्षित करें" else "Save") }
            },
            dismissButton = { TextButton(onClick = { showQuickAddDialog = false }) { Text(if (isHindi) "रद्द करें" else "Cancel") } }
        )
    }

    if (showPostGalleryDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showPostGalleryDeleteDialog = false },
            title = { Text(if (isHindi) "फ़ाइल एन्क्रिप्ट हो गई" else "Encrypted Copy Saved") },
            text = { Text(if (isHindi) "आपकी फ़ाइल AES-256 तिजोरी में सुरक्षित हो गई है। आप गैलरी से मूल कॉपी हटा सकते हैं।" else "Your file is locked inside private AES-256 storage. You may now delete the unencrypted original copy from your Gallery.") },
            confirmButton = { Button(onClick = { showPostGalleryDeleteDialog = false }) { Text("OK") } }
        )
    }
}

@Composable
private fun HomeTabScreen(
    padding: PaddingValues, langTag: String, summary: MonthlySummaryEntity, records: List<RecordEntity>,
    onPickBillPhoto: () -> Unit, onQuickAddEntry: () -> Unit, onShowGuide: (String) -> Unit
) {
    val isHindi = langTag == "hi"
    val isHinglish = langTag == "hi-Latn"
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(if (isHindi) "इस महीने का सारांश (${summary.yearMonth})" else "This Month (${summary.yearMonth})", style = MaterialTheme.typography.labelLarge, color = Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(if (isHindi) "खर्च: ₹${summary.totalSpend.toInt()} • आय: ₹${summary.totalIncome.toInt()}" else "Spend: ₹${summary.totalSpend.toInt()} • Income: ₹${summary.totalIncome.toInt()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            isHindi -> "नकद: ₹${summary.cashBalance.toInt()} | बकाया उधार: ₹${summary.pendingUdhar.toInt()}"
                            isHinglish -> "Cash: ₹${summary.cashBalance.toInt()} | Pending Udhar: ₹${summary.pendingUdhar.toInt()}"
                            else -> "Cash: ₹${summary.cashBalance.toInt()} | Pending Credit: ₹${summary.pendingUdhar.toInt()}"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = Color(0xFF34D399)
                    )
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onPickBillPhoto, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PhotoLibrary, null); Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "बिल स्कैन" else "Scan Photo")
                }
                IconButton(onClick = { onShowGuide("photo_import") }) { Icon(Icons.Rounded.HelpOutline, "Help") }
                OutlinedButton(onClick = onQuickAddEntry, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, null); Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "एंट्री जोड़ें" else "Add Entry")
                }
            }
        }
        item {
            Text(if (isHindi) "हालिया एन्क्रिप्टेड रिकॉर्ड (${records.size})" else "Recent Encrypted Records (${records.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8))
        }
        items(records) { rec ->
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, fontWeight = FontWeight.SemiBold)
                        Text("${rec.moduleType} • ${rec.status} • ${timeFmt.format(Date(rec.timestamp))}", style = MaterialTheme.typography.labelSmall, color = if (rec.status == "UNVERIFIED") Color(0xFFFBBF24) else Color(0xFF94A3B8))
                    }
                    Text("₹${rec.amount.toInt()}", fontWeight = FontWeight.Bold, color = if (rec.moduleType == "INCOME") Color(0xFF34D399) else Color(0xFFF1F5F9))
                }
            }
        }
    }
}

@Composable
private fun VoiceGestureTabScreen(padding: PaddingValues, langTag: String, onOpenGesturePad: () -> Unit, onShowGuide: () -> Unit) {
    val isHindi = langTag == "hi"
    Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (isHindi) "जेस्चर और त्वरित एंट्री पैड" else "Gesture & Quick Drop-Box Pad", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(if (isHindi) "पैड खोलें, €, #, e बनाएं या सीधे राशि लिखकर तुरंत एंट्री सेव करें।" else "Open the pad to draw €, #, or e symbols or enter quick amounts with audio confirmation.", color = Color(0xFF94A3B8))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenGesturePad) { Text(if (isHindi) "जेस्चर पैड खोलें" else "Open Gesture Pad") }
            OutlinedButton(onClick = onShowGuide) { Text(if (isHindi) "नियम देखें" else "View Rules") }
        }
    }
}

@Composable
private fun VaultTabScreen(padding: PaddingValues, langTag: String, records: List<RecordEntity>, onImportPhoto: () -> Unit, onExport: (ExportFormat) -> Unit) {
    val isHindi = langTag == "hi"
    val mediaRecords = records.filter { it.encryptedFilePath != null }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(if (isHindi) "एन्क्रिप्टेड बिल और दस्तावेज़ तिजोरी" else "Encrypted Bills & Document Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImportPhoto) { Text(if (isHindi) "फ़ोटो स्कैन करें" else "Scan & Lock File") }
                OutlinedButton(onClick = { onExport(ExportFormat.PDF) }) { Text("Export PDF") }
            }
        }
        item { Text(if (isHindi) "सुरक्षित फ़ाइलें: ${mediaRecords.size}" else "Stored Encrypted Files: ${mediaRecords.size}", color = Color(0xFF34D399)) }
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
    padding: PaddingValues, langTag: String, appLockEnabled: Boolean, cryptoLabel: String,
    onToggleAppLock: (Boolean) -> Unit, onOpenLanguagePicker: () -> Unit, onExport: (ExportFormat) -> Unit, onShowGuide: (String) -> Unit
) {
    val isHindi = langTag == "hi"
    Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (isHindi) "सुरक्षा और डेटा एक्सपोर्ट" else "Security & Data Export", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (isHindi) "ऐप लॉक (Fingerprint / PIN)" else "App Lock (Biometric / Device PIN)", fontWeight = FontWeight.SemiBold)
                    Text(if (isHindi) "खोलते समय फोन लॉक अनिवार्य करें" else "Require device authentication on open", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
                IconButton(onClick = { onShowGuide("app_lock") }) { Icon(Icons.Rounded.HelpOutline, null) }
                Switch(checked = appLockEnabled, onCheckedChange = onToggleAppLock)
            }
        }
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (isHindi) "डेटा एक्सपोर्ट करें (PDF / Excel / Text)" else "Export Ledger Data (PDF / Excel / Text)", fontWeight = FontWeight.SemiBold)
                Text(if (isHindi) "फ़ाइल Downloads/Wallet_Ledger_Exports में सेव होगी।" else "Saves directly to Downloads/Wallet_Ledger_Exports and opens Share Sheet.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onExport(ExportFormat.PDF) }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(16.dp)); Spacer(modifier = Modifier.width(4.dp)); Text("PDF") }
                    Button(onClick = { onExport(ExportFormat.EXCEL_CSV) }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.TableChart, null, modifier = Modifier.size(16.dp)); Spacer(modifier = Modifier.width(4.dp)); Text("Excel") }
                    OutlinedButton(onClick = { onExport(ExportFormat.TEXT) }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Description, null, modifier = Modifier.size(16.dp)); Spacer(modifier = Modifier.width(4.dp)); Text("Text") }
                }
            }
        }
        OutlinedButton(onClick = onOpenLanguagePicker, modifier = Modifier.fillMaxWidth()) {
            Text(when (langTag) { "hi" -> "भाषा बदलें: हिन्दी (Locked)"; "hi-Latn" -> "Language: Hinglish (Locked)"; else -> "Language: Pure English (Locked)" })
        }
        Text("Encryption: $cryptoLabel", style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
    }
}
