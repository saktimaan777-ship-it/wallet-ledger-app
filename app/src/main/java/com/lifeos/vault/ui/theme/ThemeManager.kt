package com.lifeos.vault.ui.theme

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class ThemeComboPreset(
    val name: String,
    val hue: Float,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long
)

object ThemePreferences {
    private const val PREFS = "lifeos_theme_prefs"
    private const val KEY_HUE = "seed_hue"
    private const val KEY_SURFACE = "surface_mode" // DARK, AMOLED, LIGHT
    private const val KEY_PRESET = "preset_name"

    val presets = listOf(
        ThemeComboPreset("Emerald Vault", 158f, 0xFF10B981, 0xFF34D399, 0xFF059669),
        ThemeComboPreset("Cyber Cyan", 198f, 0xFF38BDF8, 0xFF22D3EE, 0xFF0284C7),
        ThemeComboPreset("Royal Indigo", 242f, 0xFF818CF8, 0xFFA78BFA, 0xFF4F46E5),
        ThemeComboPreset("Solar Amber", 38f, 0xFFF59E0B, 0xFFFBBF24, 0xFFD97706),
        ThemeComboPreset("Crimson Rose", 346f, 0xFFFB7185, 0xFFF43F5E, 0xFFE11D48),
        ThemeComboPreset("Teal Mint", 174f, 0xFF2DD4BF, 0xFF5EEAD4, 0xFF0D9488)
    )

    var currentHue by mutableFloatStateOf(158f)
    var surfaceMode by mutableStateOf("DARK")
    var selectedPreset by mutableStateOf("Emerald Vault")

    fun load(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        currentHue = sp.getFloat(KEY_HUE, 158f)
        surfaceMode = sp.getString(KEY_SURFACE, "DARK") ?: "DARK"
        selectedPreset = sp.getString(KEY_PRESET, "Emerald Vault") ?: "Emerald Vault"
    }

    fun save(context: Context, hue: Float, surface: String, presetName: String = "Custom Wheel") {
        currentHue = ((hue % 360f) + 360f) % 360f
        surfaceMode = surface
        selectedPreset = presetName
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_HUE, currentHue)
            .putString(KEY_SURFACE, surfaceMode)
            .putString(KEY_PRESET, selectedPreset)
            .apply()
    }

    fun buildColorScheme(hue: Float = currentHue, mode: String = surfaceMode): ColorScheme {
        val h = ((hue % 360f) + 360f) % 360f
        val primary = Color.hsl(h, 0.78f, if (mode == "LIGHT") 0.38f else 0.54f)
        val secondary = Color.hsl((h + 32f) % 360f, 0.70f, if (mode == "LIGHT") 0.42f else 0.62f)
        val tertiary = Color.hsl((h + 180f) % 360f, 0.65f, if (mode == "LIGHT") 0.44f else 0.64f)

        return when (mode) {
            "LIGHT" -> lightColorScheme(
                primary = primary,
                secondary = secondary,
                tertiary = tertiary,
                background = Color(0xFFF8FAFC),
                surface = Color(0xFFFFFFFF),
                onPrimary = Color.White,
                onBackground = Color(0xFF0F172A),
                onSurface = Color(0xFF0F172A)
            )
            "AMOLED" -> darkColorScheme(
                primary = primary,
                secondary = secondary,
                tertiary = tertiary,
                background = Color(0xFF000000),
                surface = Color(0xFF090D0C),
                onPrimary = Color.White,
                onBackground = Color(0xFFF8FAFC),
                onSurface = Color(0xFFF8FAFC)
            )
            else -> darkColorScheme(
                primary = primary,
                secondary = secondary,
                tertiary = tertiary,
                background = Color(0xFF0D0F12),
                surface = Color(0xFF161A20),
                onPrimary = Color.White,
                onBackground = Color(0xFFF1F5F9),
                onSurface = Color(0xFFF1F5F9)
            )
        }
    }
}

@Composable
fun CircularColorChartPicker(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    var hue by remember { mutableFloatStateOf(ThemePreferences.currentHue) }
    var surface by remember { mutableStateOf(ThemePreferences.surfaceMode) }
    var presetLabel by remember { mutableStateOf(ThemePreferences.selectedPreset) }

    val primaryColor = Color.hsl(hue, 0.78f, 0.54f)
    val secondaryColor = Color.hsl((hue + 32f) % 360f, 0.70f, 0.62f)
    val accentColor = Color.hsl((hue + 180f) % 360f, 0.65f, 0.64f)

    fun updateHueFromOffset(offset: Offset, center: Offset) {
        val dx = offset.x - center.x
        val dy = offset.y - center.y
        val deg = ((atan2(dy, dx) * (180.0 / PI)).toFloat() + 360f) % 360f
        hue = deg
        presetLabel = "Custom Wheel (${deg.toInt()}°)"
        ThemePreferences.save(context, hue, surface, presetLabel)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) {
                    Text("‹ Back", color = primaryColor, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Theme & Circular Color Chart",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Interactive Canvas Radial Color Wheel
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Tap or Drag Around the Circular Spectrum Ring",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )

                    val sweepColors = remember {
                        (0..360 step 15).map { Color.hsl(it.toFloat(), 0.85f, 0.55f) }
                    }

                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures { pos ->
                                        updateHueFromOffset(pos, Offset(size.width / 2f, size.height / 2f))
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        updateHueFromOffset(change.position, Offset(size.width / 2f, size.height / 2f))
                                    }
                                }
                        ) {
                            val strokeW = 28.dp.toPx()
                            val radius = (size.minDimension - strokeW) / 2f
                            val center = Offset(size.width / 2f, size.height / 2f)

                            // Outer 360-degree spectrum ring
                            drawCircle(
                                brush = Brush.sweepGradient(sweepColors, center = center),
                                radius = radius,
                                center = center,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )

                            // Inner triad harmony arcs
                            drawCircle(
                                color = secondaryColor.copy(alpha = 0.35f),
                                radius = radius * 0.62f,
                                center = center
                            )
                            drawCircle(
                                color = primaryColor,
                                radius = radius * 0.44f,
                                center = center
                            )

                            // Selector thumb on ring
                            val rad = (hue * PI / 180.0).toFloat()
                            val thumbX = center.x + radius * cos(rad)
                            val thumbY = center.y + radius * sin(rad)
                            drawCircle(
                                color = Color.White,
                                radius = 12.dp.toPx(),
                                center = Offset(thumbX, thumbY)
                            )
                            drawCircle(
                                color = primaryColor,
                                radius = 8.dp.toPx(),
                                center = Offset(thumbX, thumbY)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${hue.toInt()}°", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            Text("Hue", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                        }
                    }

                    // Harmonious Triad Swatches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SwatchPill("Primary", primaryColor)
                        SwatchPill("Secondary", secondaryColor)
                        SwatchPill("Accent", accentColor)
                    }
                }
            }

            // Surface Mode Toggle: Dark / AMOLED-Black / Light
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("DARK" to "Dark", "AMOLED" to "AMOLED Black", "LIGHT" to "Light").forEach { (code, label) ->
                    FilterChip(
                        selected = surface == code,
                        onClick = {
                            surface = code
                            ThemePreferences.save(context, hue, surface, presetLabel)
                        },
                        label = { Text(label, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Harmonious Combination Presets
            Text("Harmonious Combination Presets", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemePreferences.presets.forEach { preset ->
                    Surface(
                        onClick = {
                            hue = preset.hue
                            presetLabel = preset.name
                            ThemePreferences.save(context, hue, surface, preset.name)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.5.dp,
                            if (presetLabel == preset.name) Color(preset.primaryHex) else Color.Gray.copy(alpha = 0.3f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(preset.primaryHex)))
                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(preset.secondaryHex)))
                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(preset.accentHex)))
                            Text(preset.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Live Mini-Preview Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, primaryColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Live Mini-Preview • $presetLabel", color = primaryColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Monthly Spend: ₹24,850", color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { ThemePreferences.save(context, hue, surface, presetLabel) },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                    ) {
                        Text("Active", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchPill(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(color))
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
