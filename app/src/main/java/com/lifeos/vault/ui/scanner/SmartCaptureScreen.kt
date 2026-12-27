package com.lifeos.vault.ui.scanner

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.lifeos.vault.data.db.AppDatabase
import com.lifeos.vault.data.db.RecordEntity
import com.lifeos.vault.data.ocr.OcrReceiptAnalyzer
import com.lifeos.vault.ui.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume

@Composable
fun SmartCaptureScreen(
    padding: PaddingValues,
    onPickBillPhoto: () -> Unit,
    onQuickAddEntry: () -> Unit,
    onOpenLockScreenVoice: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.create(context).lifeOsDao() }

    var selectedMode by remember { mutableStateOf("Multi-Shot Bill & Warranty") }
    val modes = listOf("Multi-Shot Bill & Warranty", "UPI QR Pay", "Serial / IMEI OCR")

    // Multi-shot camera pages session state
    val capturedCameraPages = remember { mutableStateListOf<Uri>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    // Inline Manual Entry Dialog state
    var showManualDialog by remember { mutableStateOf(false) }
    var manualTitle by remember { mutableStateOf("") }
    var manualParty by remember { mutableStateOf("") }
    var manualAmount by remember { mutableStateOf("") }
    var manualModule by remember { mutableStateOf("EXPENSE") }
    var manualPaymentMode by remember { mutableStateOf("UPI") }
    var manualStatus by remember { mutableStateOf("SETTLED") }

    // Voice recognition confirmation dialog state
    var recognizedVoiceText by remember { mutableStateOf<String?>(null) }

    fun buildSourceMeta(sourceTag: String, extraNote: String = ""): String {
        return JSONObject().apply {
            put("source", sourceTag)
            if (extraNote.isNotBlank()) put("note", extraNote)
        }.toString()
    }

    suspend fun processImageUrisBatch(uris: List<Uri>, sourceTag: String) {
        if (uris.isEmpty()) return
        isProcessing = true
        var savedCount = 0
        withContext(Dispatchers.IO) {
            for ((idx, uri) in uris.withIndex()) {
                val res = runCatching { OcrReceiptAnalyzer.analyzeImageUri(context, uri) }.getOrNull()
                val title = res?.title?.takeIf { it.isNotBlank() } ?: "Scanned Receipt #${idx + 1}"
                val merchant = res?.merchant?.takeIf { it.isNotBlank() } ?: "Captured Receipt"
                val amount = res?.detectedAmount ?: 0.0
                val module = res?.moduleType?.takeIf { it.isNotBlank() } ?: "BILL"
                val status = if (res?.status == "PENDING_REFUND") "PENDING_REFUND" else "SETTLED"
                dao.insertRecordAndUpdateSummary(
                    RecordEntity(
                        moduleType = module,
                        title = title,
                        merchantOrPerson = merchant,
                        amount = amount,
                        paymentMode = "UPI",
                        status = status,
                        encryptedFilePath = uri.toString(),
                        metadataJson = buildSourceMeta(sourceTag, res?.rawSnippet?.take(140).orEmpty())
                    )
                )
                savedCount++
            }
        }
        isProcessing = false
        statusBanner = "Processed & saved $savedCount page(s) to Vault ($sourceTag)."
        Toast.makeText(context, "Saved $savedCount scanned page(s)!", Toast.LENGTH_SHORT).show()
    }

    // 1. Multi-image Gallery Picker (PickMultipleVisualMedia)
    val multiGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch { processImageUrisBatch(uris, "SCAN") }
        }
    }

    // 2. Camera Multi-Page Capture Launcher
    val cameraPageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            capturedCameraPages.add(uri)
            statusBanner = "Page ${capturedCameraPages.size} captured. Add more pages or tap Process."
        }
    }

    fun launchNextCameraPage() {
        val scanDir = File(context.cacheDir, "multishot_scans").apply { mkdirs() }
        val photoFile = File(scanDir, "page_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        cameraPageLauncher.launch(uri)
    }

    // 3. Multi-Document / File Picker (PDF, Excel, Word, CSV, Text)
    val multiDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessing = true
                var importedCount = 0
                withContext(Dispatchers.IO) {
                    for (uri in uris) {
                        val fileName = getDisplayFileName(context, uri)
                        val extractedText = extractDocumentText(context, uri, fileName)
                        val parsedRecords = parseTextIntoRecords(extractedText, fileName, uri.toString())
                        for (rec in parsedRecords) {
                            dao.insertRecordAndUpdateSummary(rec)
                            importedCount++
                        }
                    }
                }
                isProcessing = false
                statusBanner = "Imported $importedCount record(s) from ${uris.size} file(s)."
                Toast.makeText(context, "Imported $importedCount record(s) from files!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 4. Native Android Speech Recognizer Launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                recognizedVoiceText = spoken
                val parsed = parseVoiceCommandToRecord(spoken)
                scope.launch(Dispatchers.IO) {
                    dao.insertRecordAndUpdateSummary(parsed)
                }
                statusBanner = "Voice saved: ${parsed.title} • ₹${parsed.amount.toInt()} (${parsed.moduleType})"
                Toast.makeText(context, "Voice entry saved: ₹${parsed.amount.toInt()}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchNativeSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak expense, income, or udhar (e.g. Paid 450 groceries UPI)")
        }
        runCatching {
            speechLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(context, "Speech recognizer unavailable; opening quick voice box.", Toast.LENGTH_SHORT).show()
            onOpenLockScreenVoice()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(padding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
    ) {
        item {
            Text("Smart Scan & Capture", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "Multi-page camera/gallery OCR, document import, voice & manual entry",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        // Mode Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                modes.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode, fontSize = 12.sp) }
                    )
                }
            }
        }

        if (isProcessing) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldBadgeBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = EmeraldPrimary,
                            strokeWidth = 2.dp
                        )
                        Text("Running offline OCR & document parser...", color = EmeraldPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (statusBanner != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF102A22),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusBanner.orEmpty(), color = EmeraldPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { statusBanner = null }) {
                            Text("OK", color = TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Multi-Shot Camera & Multi-Photo Viewfinder Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardDark,
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(EmeraldBadgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Search, null, tint = EmeraldPrimary, modifier = Modifier.size(28.dp))
                    }
                    Text(selectedMode, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Capture multiple bill pages in one camera session or select multiple receipt photos from Gallery.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )

                    // Live Multi-Page Camera Counter Strip
                    if (capturedCameraPages.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0E1714),
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Captured Pages: ${capturedCameraPages.size}",
                                        color = EmeraldPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(onClick = { capturedCameraPages.clear() }) {
                                        Text("Clear", color = DangerRed, fontSize = 11.sp)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    capturedCameraPages.forEachIndexed { idx, _ ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = EmeraldBadgeBg,
                                            border = BorderStroke(1.dp, EmeraldPrimary)
                                        ) {
                                            Text(
                                                "Page ${idx + 1}",
                                                color = EmeraldPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        val batch = capturedCameraPages.toList()
                                        capturedCameraPages.clear()
                                        scope.launch { processImageUrisBatch(batch, "SCAN") }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Process ${capturedCameraPages.size} Page(s) with Batch OCR",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { launchNextCameraPage() },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (capturedCameraPages.isEmpty()) "Camera Shot" else "+ Next Page",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                multiGalleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Multi-Photo", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Document / File Import & Native Speech Voice Entry Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        multiDocLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/csv",
                                "text/comma-separated-values",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/msword",
                                "text/plain"
                            )
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.List, null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                        Text("Pick Document / File", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("PDF, Excel, Word, CSV, TXT", color = TextSecondary, fontSize = 11.sp)
                    }
                }

                Surface(
                    onClick = { launchNativeSpeechRecognizer() },
                    shape = RoundedCornerShape(16.dp),
                    color = CardDark,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Call, null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                        Text("Voice Entry", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Google Speech Mic Dialog", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        // Manual Add Entry Card (Moved here from Home)
        item {
            Surface(
                onClick = { showManualDialog = true },
                shape = RoundedCornerShape(16.dp),
                color = CardDark,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EmeraldBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Edit, null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Manual Add Entry", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Type expense, income, udhar, bill, or warranty directly", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                    Text("Add ›", color = EmeraldPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Manual Add Entry Dialog
    if (showManualDialog) {
        val moduleOptions = listOf("EXPENSE", "INCOME", "UDHAR", "BILL", "REFUND", "WARRANTY", "MEDICINE", "EMI", "FUEL")
        val modeOptions = listOf("UPI", "CASH", "BANK", "CARD")
        val statusOptions = listOf("SETTLED", "PENDING_UDHAR", "PENDING_REFUND")

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = CardDark,
            title = { Text("Manual Add Entry", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualTitle,
                        onValueChange = { manualTitle = it },
                        label = { Text("Title / Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = manualParty,
                        onValueChange = { manualParty = it },
                        label = { Text("Merchant / Person Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = manualAmount,
                        onValueChange = { manualAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Amount (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Category", color = TextSecondary, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        moduleOptions.forEach { mod ->
                            FilterChip(
                                selected = manualModule == mod,
                                onClick = {
                                    manualModule = mod
                                    if (mod == "UDHAR") manualStatus = "PENDING_UDHAR"
                                    else if (mod == "REFUND") manualStatus = "PENDING_REFUND"
                                    else manualStatus = "SETTLED"
                                },
                                label = { Text(mod, fontSize = 10.sp) }
                            )
                        }
                    }
                    Text("Payment Mode", color = TextSecondary, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        modeOptions.forEach { pm ->
                            FilterChip(
                                selected = manualPaymentMode == pm,
                                onClick = { manualPaymentMode = pm },
                                label = { Text(pm, fontSize = 10.sp) }
                            )
                        }
                    }
                    Text("Status", color = TextSecondary, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        statusOptions.forEach { st ->
                            FilterChip(
                                selected = manualStatus == st,
                                onClick = { manualStatus = st },
                                label = { Text(st, fontSize = 10.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = manualAmount.toDoubleOrNull() ?: 0.0
                        if (manualTitle.isNotBlank() || amt > 0.0) {
                            val record = RecordEntity(
                                moduleType = manualModule,
                                title = manualTitle.ifBlank { "$manualModule Entry" },
                                merchantOrPerson = manualParty.ifBlank { "Manual Entry" },
                                amount = amt,
                                paymentMode = manualPaymentMode,
                                status = manualStatus,
                                metadataJson = buildSourceMeta("MANUAL")
                            )
                            scope.launch(Dispatchers.IO) {
                                dao.insertRecordAndUpdateSummary(record)
                            }
                            manualTitle = ""
                            manualParty = ""
                            manualAmount = ""
                            showManualDialog = false
                            statusBanner = "Saved manual entry: ${record.title} (₹${amt.toInt()})"
                            Toast.makeText(context, "Entry saved!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Save Entry", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

private fun getDisplayFileName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "document"
            }
        }
    }
    return uri.lastPathSegment ?: "document"
}

private suspend fun extractDocumentText(context: Context, uri: Uri, fileName: String): String {
    val lower = fileName.lowercase(Locale.getDefault())
    return when {
        lower.endsWith(".pdf") -> extractPdfTextWithRenderer(context, uri)
        lower.endsWith(".xlsx") || lower.endsWith(".docx") -> extractOfficeXmlText(context, uri)
        else -> runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        }.getOrDefault("")
    }
}

private suspend fun extractPdfTextWithRenderer(context: Context, uri: Uri): String {
    return runCatching {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return ""
        val renderer = PdfRenderer(pfd)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val sb = StringBuilder()
        val maxPages = renderer.pageCount.coerceAtMost(5)
        for (i in 0 until maxPages) {
            val page = renderer.openPage(i)
            val bmp = Bitmap.createBitmap(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            val text = suspendCancellableCoroutine<String> { cont ->
                recognizer.process(InputImage.fromBitmap(bmp, 0))
                    .addOnSuccessListener { cont.resume(it.text) }
                    .addOnFailureListener { cont.resume("") }
            }
            sb.appendLine(text)
            bmp.recycle()
        }
        renderer.close()
        pfd.close()
        sb.toString()
    }.getOrDefault("")
}

private fun extractOfficeXmlText(context: Context, uri: Uri): String {
    return runCatching {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val n = entry.name
                    if (n.endsWith(".xml") && (n.contains("sharedStrings") || n.contains("sheet") || n.contains("document"))) {
                        val xml = zis.bufferedReader().readText()
                        val cleaned = xml.replace(Regex("<[^>]+>"), " ").replace(Regex("\s+"), " ").trim()
                        if (cleaned.isNotBlank()) sb.appendLine(cleaned)
                    }
                    entry = zis.nextEntry
                }
            }
        }
        sb.toString()
    }.getOrDefault("")
}

private fun parseTextIntoRecords(rawText: String, fileName: String, uriStr: String): List<RecordEntity> {
    val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
    val amountRegex = Regex("(?:₹|rs\.?|inr)?\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)", RegexOption.IGNORE_CASE)
    val meta = JSONObject().apply {
        put("source", "FILE")
        put("fileName", fileName)
    }.toString()

    // Check if CSV/Excel rows have multiple transactions
    val rowRecords = mutableListOf<RecordEntity>()
    if (fileName.endsWith(".csv", true) || fileName.endsWith(".xlsx", true) || fileName.endsWith(".xls", true)) {
        for (line in lines.take(25)) {
            val cols = line.split(",", ";", "	").map { it.trim() }.filter { it.isNotBlank() }
            val amt = cols.firstNotNullOfOrNull { it.replace(",", "").toDoubleOrNull() }
            if (amt != null && amt > 0.0) {
                val label = cols.firstOrNull { it.toDoubleOrNull() == null } ?: fileName
                rowRecords.add(
                    RecordEntity(
                        moduleType = "EXPENSE",
                        title = label.take(60),
                        merchantOrPerson = fileName,
                        amount = amt,
                        paymentMode = "BANK",
                        status = "SETTLED",
                        encryptedFilePath = uriStr,
                        metadataJson = meta
                    )
                )
            }
        }
    }
    if (rowRecords.isNotEmpty()) return rowRecords

    val detectedAmt = amountRegex.findAll(rawText)
        .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
        .filter { it in 1.0..10_000_000.0 }
        .maxOrNull() ?: 0.0

    val lower = rawText.lowercase(Locale.getDefault())
    val moduleType = when {
        lower.contains("warranty") -> "WARRANTY"
        lower.contains("refund") || lower.contains("return") -> "REFUND"
        lower.contains("salary") || lower.contains("credited") -> "INCOME"
        lower.contains("medicine") || lower.contains("pharmacy") -> "MEDICINE"
        lower.contains("emi") || lower.contains("loan") -> "EMI"
        else -> "BILL"
    }

    return listOf(
        RecordEntity(
            moduleType = moduleType,
            title = fileName.substringBeforeLast(".").ifBlank { "Imported Document" },
            merchantOrPerson = lines.firstOrNull()?.take(48) ?: fileName,
            amount = detectedAmt,
            paymentMode = "BANK",
            status = if (moduleType == "REFUND") "PENDING_REFUND" else "SETTLED",
            encryptedFilePath = uriStr,
            metadataJson = meta
        )
    )
}

private fun parseVoiceCommandToRecord(spoken: String): RecordEntity {
    val lower = spoken.lowercase(Locale.getDefault())
    val amountRegex = Regex("(\d+(?:,\d{3})*(?:\.\d{1,2})?)")
    val amount = amountRegex.find(spoken)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0

    val moduleType = when {
        lower.contains("income") || lower.contains("salary") || lower.contains("received") -> "INCOME"
        lower.contains("udhar") || lower.contains("lent") || lower.contains("borrowed") || lower.contains("due") -> "UDHAR"
        lower.contains("refund") || lower.contains("return") -> "REFUND"
        lower.contains("warranty") -> "WARRANTY"
        lower.contains("medicine") || lower.contains("doctor") || lower.contains("tablet") -> "MEDICINE"
        lower.contains("petrol") || lower.contains("diesel") || lower.contains("fuel") -> "FUEL"
        lower.contains("emi") || lower.contains("loan") -> "EMI"
        lower.contains("bill") || lower.contains("electricity") || lower.contains("recharge") -> "BILL"
        else -> "EXPENSE"
    }

    val paymentMode = when {
        lower.contains("cash") -> "CASH"
        lower.contains("card") || lower.contains("credit") || lower.contains("debit") -> "CARD"
        lower.contains("bank") || lower.contains("neft") || lower.contains("imps") -> "BANK"
        else -> "UPI"
    }

    val status = when (moduleType) {
        "UDHAR" -> "PENDING_UDHAR"
        "REFUND" -> "PENDING_REFUND"
        else -> "SETTLED"
    }

    val meta = JSONObject().apply {
        put("source", "VOICE")
        put("transcript", spoken)
    }.toString()

    return RecordEntity(
        moduleType = moduleType,
        title = spoken.take(52),
        merchantOrPerson = "Voice Capture",
        amount = amount,
        paymentMode = paymentMode,
        status = status,
        metadataJson = meta
    )
}
