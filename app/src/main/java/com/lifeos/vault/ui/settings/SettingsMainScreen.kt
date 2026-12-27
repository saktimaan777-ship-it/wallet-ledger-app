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

enum class SettingsRoute { MAIN, WALLETS_ACCOUNTS, WHATSAPP_ALERTS }

@Composable
fun SettingsFlowHost(
    appLockEnabled: Boolean,
    cryptoLabel: String,
    onToggleAppLock: (Boolean) -> Unit,
    onExport: (ExportFormat) -> Unit,
    onCreatePrivateBackup: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onWipeAllData: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    var currentRoute by remember { mutableStateOf(SettingsRoute.MAIN) }
    when (currentRoute) {
        SettingsRoute.MAIN -> SettingsMainScreen(
            appLockEnabled = appLockEnabled,
            cryptoLabel = cryptoLabel,
            onToggleAppLock = onToggleAppLock,
            onExport = onExport,
            onCreatePrivateBackup = onCreatePrivateBackup,
            onOpenLanguagePicker = onOpenLanguagePicker,
            onWipeAllData = onWipeAllData,
            onOpenWallets = { currentRoute = SettingsRoute.WALLETS_ACCOUNTS },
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
                    SettingsNavRow(Icons.Default.Call, "Lock-Screen Voice Logger", "Hands-free voice entries from lock screen") { }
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
