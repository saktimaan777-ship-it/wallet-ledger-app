package com.lifeos.vault.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import java.util.Locale

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lifeos.vault.LifeOsApplication
import com.lifeos.vault.data.db.RecordEntity
import kotlinx.coroutines.launch
import kotlin.math.abs

class LockScreenDropBoxActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContainer = (application as LifeOsApplication).container

        setContent {
            val darkColors = darkColorScheme(
                primary = Color(0xFF38BDF8),
                secondary = Color(0xFF34D399),
                background = Color(0xFF090B0E),
                surface = Color(0xFF14181F)
            )
            MaterialTheme(colorScheme = darkColors) {
                val scope = rememberCoroutineScope()
                val strokes = remember { mutableStateListOf<List<Offset>>() }
                var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
                var detectedSymbol by remember { mutableStateOf("Draw €, #, e, or write amount below") }
                var quickAmount by remember { mutableStateOf("") }
                var quickNote by remember { mutableStateOf("") }

        val autoVoice = intent?.getBooleanExtra("AUTO_VOICE", false) == true
        val voiceLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { res ->
            if (res.resultCode == Activity.RESULT_OK) {
                val spoken = res.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotEmpty()) {
                    val numMatch = Regex("(\\d+(?:\\.\\d+)?)").find(spoken.replace(",", ""))
                    val parsedAmt = numMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
                    val cleanedNote = spoken.replace(Regex("\\d+(?:\\.\\d+)?"), "").trim().ifBlank { "Voice Entry" }
                    quickAmount = if (parsedAmt > 0.0) parsedAmt.toString().removeSuffix(".0") else ""
                    quickNote = cleanedNote
                    detectedSymbol = "Heard: $spoken"
                    if (parsedAmt > 0.0) {
                        val modType = if (spoken.lowercase().contains("bill") || spoken.lowercase().contains("warranty")) "BILL"
                        else if (spoken.lowercase().contains("udhar") || spoken.lowercase().contains("lent")) "UDHAR"
                        else "EXPENSE"
                        scope.launch {
                            appContainer.dao.insertRecordWithAtomicSummary(
                                RecordEntity(
                                    moduleType = modType,
                                    title = cleanedNote,
                                    merchantOrPerson = "Voice Entry",
                                    amount = parsedAmt,
                                    status = if (modType == "UDHAR") "PENDING_UDHAR" else "SETTLED"
                                )
                            )
                            detectedSymbol = "Data feeded: $cleanedNote (INR$parsedAmt)"; android.widget.Toast.makeText(this@LockScreenDropBoxActivity, "Data feeded: $cleanedNote (INR$parsedAmt)", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        val startVoiceCapture = {
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak expense, e.g. 250 grocery")
            }
            runCatching { voiceLauncher.launch(speechIntent) }
                .onFailure { detectedSymbol = "Speech service unavailable on device" }
        }
        LaunchedEffect(autoVoice) {
            if (autoVoice) startVoiceCapture()
        }

                var statusBanner by remember { mutableStateOf("") }

                var tts by remember { mutableStateOf<TextToSpeech?>(null) }
                LaunchedEffect(Unit) {
                    runCatching {
                        tts = TextToSpeech(applicationContext) { st ->
                            if (st == TextToSpeech.SUCCESS) {
                                runCatching { tts?.language = Locale.ENGLISH }
                            }
                        }
                    }
                }
                DisposableEffect(Unit) {
                    onDispose {
                        runCatching {
                            tts?.stop()
                            tts?.shutdown()
                        }
                    }
                }

                fun playConfirmFeedback(message: String) {
                    runCatching {
                        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                        tone.startTone(ToneGenerator.TONE_PROP_ACK, 180)
                    }
                    runCatching {
                        tts?.speak("Data feeded", TextToSpeech.QUEUE_FLUSH, null, "gesture_ack")
                    }
                    statusBanner = message
                }

                fun classifyGesture(allStrokes: List<List<Offset>>): Pair<String, String> {
                    val strokeCount = allStrokes.size
                    val pts = allStrokes.flatten()
                    if (pts.size < 4) return "EXPENSE" to "Quick Gesture Entry"
                    val minX = pts.minOf { it.x }
                    val maxX = pts.maxOf { it.x }
                    val minY = pts.minOf { it.y }
                    val maxY = pts.maxOf { it.y }
                    val width = (maxX - minX).coerceAtLeast(1f)
                    val height = (maxY - minY).coerceAtLeast(1f)
                    val first = pts.first()
                    val last = pts.last()
                    val closedLoop = abs(first.x - last.x) < width * 0.35f && abs(first.y - last.y) < height * 0.35f

                    return when {
                        strokeCount >= 3 -> "BILL" to "Gesture # (Bill Entry)"
                        closedLoop -> "EXPENSE" to "Gesture e/€ (Expense Entry)"
                        width > height * 1.3f -> "EXPENSE" to "Gesture € (Quick Expense)"
                        else -> "UDHAR" to "Gesture Credit / Loan Entry"
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF090B0E))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Gesture & Quick Entry Pad",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Draw € or e (Expense), # (Bill), or enter amount directly:",
                        color = Color(0xFF94A3B8),
                        style = MaterialTheme.typography.bodySmall
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .background(Color(0xFF14181F), RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        currentStroke = listOf(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStroke = currentStroke + change.position
                                    },
                                    onDragEnd = {
                                        if (currentStroke.isNotEmpty()) {
                                            strokes.add(currentStroke)
                                            currentStroke = emptyList()
                                            val (_, label) = classifyGesture(strokes)
                                            detectedSymbol = "Detected: $label"
                                        }
                                    }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            for (stroke in strokes) {
                                if (stroke.size > 1) {
                                    val path = Path().apply {
                                        moveTo(stroke.first().x, stroke.first().y)
                                        stroke.drop(1).forEach { lineTo(it.x, it.y) }
                                    }
                                    drawPath(path, Color(0xFF38BDF8), style = Stroke(width = 8f, cap = StrokeCap.Round))
                                }
                            }
                            if (currentStroke.size > 1) {
                                val path = Path().apply {
                                    moveTo(currentStroke.first().x, currentStroke.first().y)
                                    currentStroke.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(path, Color(0xFF34D399), style = Stroke(width = 8f, cap = StrokeCap.Round))
                            }
                        }
                        Text(
                            text = detectedSymbol,
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quickAmount,
                            onValueChange = { quickAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Amount (INR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = quickNote,
                            onValueChange = { quickNote = it },
                            label = { Text("Note (Optional)") },
                            modifier = Modifier.weight(1.3f),
                            singleLine = true
                        )
                    }

                    if (statusBanner.isNotBlank()) {
                        Text(
                            text = statusBanner,
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                strokes.clear()
                                currentStroke = emptyList()
                                detectedSymbol = "Pad cleared — draw symbol"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Clear Pad")
                        }
                        Button(
                            onClick = {
                                val (modType, autoTitle) = classifyGesture(strokes)
                                val amt = quickAmount.toDoubleOrNull() ?: 0.0
                                val finalTitle = quickNote.trim().ifBlank { autoTitle }
                                scope.launch {
                                    appContainer.dao.insertRecordWithAtomicSummary(
                                        RecordEntity(
                                            moduleType = modType,
                                            title = finalTitle,
                                            merchantOrPerson = "Gesture Pad",
                                            amount = amt,
                                            status = if (modType == "UDHAR") "PENDING_UDHAR" else "SETTLED"
                                        )
                                    )
                                    strokes.clear()
                                    quickAmount = ""
                                    quickNote = ""
                                    playConfirmFeedback("Data feeded: $finalTitle (INR$amt)")
                                }
                            },
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text("Save Gesture Entry")
                        }
                    }

                    Button(
                    onClick = { startVoiceCapture() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Speak Voice Entry")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { finish() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Close Pad")
                    }
                }
            }
        }
    }
}
