package com.lifeos.vault

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.ui.LockScreenDropBoxActivity
import com.lifeos.vault.ui.guide.LocaleAndGuideManager
import com.lifeos.vault.ui.guide.SmartGuideInfo
import com.lifeos.vault.ui.security.AppLockHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : FragmentActivity() {

    private var sharedIncomingUri by mutableStateOf<Uri?>(null)
    private var sharedIncomingText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleIncomingShareIntent(intent)

        val appContainer = (application as LifeOsApplication).container
        val defaultLang = LocaleAndGuideManager.detectSystemLanguageTag()
        val fastSnap = appContainer.snapshotStore.readSnapshot(defaultLang)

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
                                onSuccess = {
                                    authError = null
                                    isUnlocked = true
                                },
                                onFailure = { err -> authError = err }
                            )
                        }
                    )
                } else {
                    LifeOsMainShell(
                        activity = this@MainActivity,
                        initialSnapshot = fastSnap,
                        incomingUri = sharedIncomingUri,
                        incomingText = sharedIncomingText,
                        onConsumeIncoming = {
                            sharedIncomingUri = null
                            sharedIncomingText = null
                        }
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
private fun AppLockGateScreen(
    errorMessage: String?,
    onRetryUnlock: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0D0F12)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Wallet Ledger Locked",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage ?: "Verify with Fingerprint, Face, or Mobile Password",
                color = Color(0xFF94A3B8),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onRetryUnlock) {
                Text("Unlock Vault")
            }
        }
    }
}

@Composable
private fun LifeOsMainShell(
    activity: FragmentActivity,
    initialSnapshot: com.lifeos.vault.data.security.DashboardFastSnapshot,
    incomingUri: Uri?,
    incomingText: String?,
    onConsumeIncoming: () -> Unit
) {
    val context = LocalContext.current
    val container = (context.applicationContext as LifeOsApplication).container
    val scope = rememberCoroutineScope()

    val currentYearMonth = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))
    }

    val liveSummary by container.dao.observeMonthlySummary(currentYearMonth)
        .collectAsState(
            initial = MonthlySummaryEntity(
                yearMonth = currentYearMonth,
                totalSpend = initialSnapshot.totalSpend,
                totalIncome = initialSnapshot.totalIncome,
                cashBalance = initialSnapshot.cashBalance,
                pendingUdhar = initialSnapshot.pendingUdhar,
                pendingRefunds = initialSnapshot.pendingRefunds
            )
        )

    val recentRecords by container.dao.observeRecentRecords(60)
        .collectAsState(initial = emptyList())

    LaunchedEffect(liveSummary) {
        liveSummary?.let {
            container.snapshotStore.writeSummarySnapshot(
                totalSpend = it.totalSpend,
                totalIncome = it.totalIncome,
                cashBalance = it.cashBalance,
                pendingUdhar = it.pendingUdhar,
                pendingRefunds = it.pendingRefunds
            )
        }
    }

    // Idle TTS pre-warm ~1 second after Dashboard render without activating microphone
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    LaunchedEffect(Unit) {
        delay(1000L)
        runCatching {
            ttsEngine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching { ttsEngine?.language = Locale.getDefault() }
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            ttsEngine?.stop()
            ttsEngine?.shutdown()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedLangTag by rememberSaveable { mutableStateOf(initialSnapshot.selectedLanguageTag) }
    var appLockEnabled by rememberSaveable { mutableStateOf(initialSnapshot.appLockEnabled) }
    var activeGuide by remember { mutableStateOf<SmartGuideInfo?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showPostGalleryDeleteDialog by remember { mutableStateOf(false) }

    // Zero-Permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val encryptedPair = container.cryptoProvider.encryptImageUriToVault(uri)
                container.dao.insertRecordWithAtomicSummary(
                    RecordEntity(
                        moduleType = "BILL",
                        title = "Encrypted Bill / Receipt",
                        merchantOrPerson = "Gallery Import",
                        amount = 0.0,
                        encryptedFilePath = encryptedPair.fullEncryptedPath,
                        encryptedThumbPath = encryptedPair.thumbEncryptedPath
                    )
                )
                showPostGalleryDeleteDialog = true
            }
        }
    }

    // Handle external Share Sheet items automatically
    LaunchedEffect(incomingUri, incomingText) {
        if (incomingUri != null) {
            val encryptedPair = container.cryptoProvider.encryptImageUriToVault(incomingUri)
            container.dao.insertRecordWithAtomicSummary(
                RecordEntity(
                    moduleType = "BILL",
                    title = "Shared Receipt / Document",
                    merchantOrPerson = "Share Sheet",
                    amount = 0.0,
                    encryptedFilePath = encryptedPair.fullEncryptedPath,
                    encryptedThumbPath = encryptedPair.thumbEncryptedPath
                )
            )
            onConsumeIncoming()
            showPostGalleryDeleteDialog = true
        } else if (!incomingText.isNullOrBlank()) {
            container.dao.insertRecordWithAtomicSummary(
                RecordEntity(
                    moduleType = "EXPENSE",
                    title = incomingText.take(60),
                    merchantOrPerson = "Shared Order Note",
                    amount = 0.0,
                    metadataJson = "{\"rawShared\":true}"
                )
            )
            onConsumeIncoming()
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Wallet Ledger",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "AES-256 Offline • Zero-Server",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF34D399)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showLanguageDialog = true }) {
                        Icon(Icons.Rounded.Language, contentDescription = "Language")
                    }
                    IconButton(
                        onClick = {
                            activeGuide = LocaleAndGuideManager.getGuide("offline_core", selectedLangTag)
                        }
                    ) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = "Smart Guide")
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    context.startActivity(Intent(context, LockScreenDropBoxActivity::class.java))
                },
                shape = CircleShape,
                containerColor = Color(0xFF38BDF8),
                contentColor = Color(0xFF0D0F12)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice & Gesture Pad")
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF161A20)) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                    label = { Text("Voice") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                    label = { Text("Vault") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Assessment, contentDescription = null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> HomeTabScreen(
                padding = innerPadding,
                summary = liveSummary ?: MonthlySummaryEntity(currentYearMonth),
                records = recentRecords,
                onPickBillPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onQuickAddEntry = { showQuickAddDialog = true },
                onShowGuide = { guideId ->
                    activeGuide = LocaleAndGuideManager.getGuide(guideId, selectedLangTag)
                }
            )
            1 -> VoiceGestureTabScreen(
                padding = innerPadding,
                onOpenGesturePad = {
                    context.startActivity(Intent(context, LockScreenDropBoxActivity::class.java))
                },
                onShowGuide = {
                    activeGuide = LocaleAndGuideManager.getGuide("lock_voice", selectedLangTag)
                }
            )
            2 -> VaultTabScreen(
                padding = innerPadding,
                records = recentRecords,
                onImportPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
            3 -> SettingsAndSecurityTabScreen(
                padding = innerPadding,
                appLockEnabled = appLockEnabled,
                cryptoLabel = container.cryptoProvider.getEncryptionAlgorithmLabel(),
                onToggleAppLock = { desired ->
                    if (desired && !AppLockHelper.canAuthenticate(activity)) {
                        activeGuide = LocaleAndGuideManager.getGuide("app_lock", selectedLangTag)
                    } else {
                        appLockEnabled = desired
                        container.snapshotStore.setAppLockEnabled(desired)
                    }
                },
                onOpenLanguagePicker = { showLanguageDialog = true },
                onShowGuide = { guideId ->
                    activeGuide = LocaleAndGuideManager.getGuide(guideId, selectedLangTag)
                }
            )
        }
    }

    // Contextual '?' Smart Guide Sheet with Speak Guide button
    activeGuide?.let { guide ->
        ModalBottomSheet(onDismissRequest = { activeGuide = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = guide.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val spoken = "${guide.title}. ${guide.whatItDoes} ${guide.limitAndRule}"
                            ttsEngine?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "guide_tts")
                        }
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak Guide", tint = Color(0xFF38BDF8))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("1. Kya Hoga:", fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                Text(guide.whatItDoes, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text("2. Kya Chahiye:", fontWeight = FontWeight.SemiBold, color = Color(0xFF34D399))
                Text(guide.whatItNeeds, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text("3. Limit aur Niyam:", fontWeight = FontWeight.SemiBold, color = Color(0xFFFBBF24))
                Text(guide.limitAndRule, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Region-Inferred Top Language + English Fallback Picker
    if (showLanguageDialog) {
        val options = remember(selectedLangTag) {
            LocaleAndGuideManager.getOrderedLanguageOptions(context)
        }
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Choose Language / भाषा चुनें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { opt ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedLangTag = opt.tag
                                    container.snapshotStore.setSelectedLanguageTag(opt.tag)
                                    showLanguageDialog = false
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (opt.tag == selectedLangTag) Color(0xFF1E3A5F) else Color(0xFF1E242B)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(opt.nativeLabel, fontWeight = FontWeight.SemiBold)
                                if (opt.isRegionalTopMatch) {
                                    Text(
                                        text = "Suggested",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF34D399)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Close") }
            }
        )
    }

    // Quick Manual Entry Dialog (Zero-Permission)
    if (showQuickAddDialog) {
        var titleText by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var moduleType by remember { mutableStateOf("EXPENSE") }

        AlertDialog(
            onDismissRequest = { showQuickAddDialog = false },
            title = { Text("Quick Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = moduleType == "EXPENSE",
                            onClick = { moduleType = "EXPENSE" },
                            label = { Text("Expense") }
                        )
                        FilterChip(
                            selected = moduleType == "UDHAR",
                            onClick = { moduleType = "UDHAR" },
                            label = { Text("Udhar") }
                        )
                        FilterChip(
                            selected = moduleType == "INCOME",
                            onClick = { moduleType = "INCOME" },
                            label = { Text("Income") }
                        )
                    }
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text("Title / Person") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (₹)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        if (titleText.isNotBlank() && amt > 0.0) {
                            scope.launch {
                                container.dao.insertRecordWithAtomicSummary(
                                    RecordEntity(
                                        moduleType = moduleType,
                                        title = titleText.trim(),
                                        merchantOrPerson = titleText.trim(),
                                        amount = amt,
                                        status = if (moduleType == "UDHAR") "PENDING_UDHAR" else "SETTLED"
                                    )
                                )
                            }
                            showQuickAddDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Post-Gallery Import Confirmation & Open Gallery Delete Prompt
    if (showPostGalleryDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showPostGalleryDeleteDialog = false },
            title = { Text("AES-256 Vault Locked") },
            text = {
                Text("Aapki file hardware AES-256 encryption mein safe ho gayi hai. Kya aap Gallery kholkar purani copy delete karna chahte hain?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPostGalleryDeleteDialog = false
                        val galleryIntent = Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                        runCatching { context.startActivity(galleryIntent) }
                    }
                ) { Text("Open Gallery") }
            },
            dismissButton = {
                TextButton(onClick = { showPostGalleryDeleteDialog = false }) { Text("Keep Both") }
            }
        )
    }
}

@Composable
private fun HomeTabScreen(
    padding: PaddingValues,
    summary: MonthlySummaryEntity,
    records: List<RecordEntity>,
    onPickBillPhoto: () -> Unit,
    onQuickAddEntry: () -> Unit,
    onShowGuide: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("This Month (${summary.yearMonth})", color = Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Spend: ₹${"%.0f".format(summary.totalSpend)}  •  Income: ₹${"%.0f".format(summary.totalIncome)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Cash: ₹${"%.0f".format(summary.cashBalance)}  |  Pending Udhar: ₹${"%.0f".format(summary.pendingUdhar)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF34D399)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onPickBillPhoto, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bill Photo")
                }
                IconButton(onClick = { onShowGuide("photo_import") }) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "Bill Photo Guide")
                }
                OutlinedButton(onClick = onQuickAddEntry, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Entry")
                }
            }
        }

        item {
            Text(
                text = "Recent Encrypted Records (${records.size})",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFF94A3B8)
            )
        }

        items(records, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${item.moduleType} • ${item.status}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Text(
                        text = "₹${"%.0f".format(item.amount)}",
                        fontWeight = FontWeight.Bold,
                        color = if (item.moduleType == "INCOME") Color(0xFF34D399) else Color(0xFFF8FAFC)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceGestureTabScreen(
    padding: PaddingValues,
    onOpenGesturePad: () -> Unit,
    onShowGuide: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dual Gesture & Voice Drop-Box", fontWeight = FontWeight.Bold)
                    IconButton(onClick = onShowGuide) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = "Voice Guide")
                    }
                }
                Text(
                    text = "Launch lock-screen gesture pad (€, #, 175) with two-way beep + haptic voice confirmation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenGesturePad) {
                    Text("Test Gesture & Voice Pad")
                }
            }
        }
    }
}

@Composable
private fun VaultTabScreen(
    padding: PaddingValues,
    records: List<RecordEntity>,
    onImportPhoto: () -> Unit
) {
    val container = (LocalContext.current.applicationContext as LifeOsApplication).container
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<RecordEntity>>(emptyList()) }

    LaunchedEffect(query) {
        searchResults = if (query.isBlank()) {
            records
        } else {
            val clean = query.trim().replace("\"", "") + "*"
            runCatching { container.dao.searchRecordsFts(clean) }.getOrDefault(emptyList())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            label = { Text("Sub-5ms Offline FTS4 Vault Search") },
            singleLine = true
        )
        Button(onClick = onImportPhoto, modifier = Modifier.fillMaxWidth()) {
            Text("Import Document via Zero-Permission Photo Picker")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(searchResults, key = { it.id }) { rec ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF34D399))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.SemiBold)
                            Text(rec.moduleType, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        }
                        Text("₹${"%.0f".format(rec.amount)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsAndSecurityTabScreen(
    padding: PaddingValues,
    appLockEnabled: Boolean,
    cryptoLabel: String,
    onToggleAppLock: (Boolean) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onShowGuide: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Full App Lock (Fingerprint / Device PIN)", fontWeight = FontWeight.Bold)
                    Text(
                        text = "Lock entire APK on launch",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                }
                IconButton(onClick = { onShowGuide("app_lock") }) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "App Lock Guide")
                }
                Switch(checked = appLockEnabled, onCheckedChange = onToggleAppLock)
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenLanguagePicker() },
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = Color(0xFF38BDF8))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Language & Smart Guide Voice", fontWeight = FontWeight.Bold)
                    Text("System Default + Regional Top Match", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF161A20))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Live Encryption & Permission Inspector", fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                Spacer(modifier = Modifier.height(6.dp))
                Text("Cipher: $cryptoLabel", style = MaterialTheme.typography.bodySmall)
                Text("Backup Policy: Strict No-Share (allowBackup=false)", style = MaterialTheme.typography.bodySmall)
                Text("SMS / Accessibility Permissions: Permanently Blocked", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
