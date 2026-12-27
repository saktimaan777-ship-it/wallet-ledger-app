package com.lifeos.vault.ui.scanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.vault.ui.settings.*

@Composable
fun SmartCaptureScreen(
    padding: PaddingValues,
    onPickBillPhoto: () -> Unit,
    onQuickAddEntry: () -> Unit,
    onOpenLockScreenVoice: () -> Unit
) {
    var selectedMode by remember { mutableStateOf("Multi-Shot Bill & Warranty") }
    val modes = listOf("UPI QR Pay", "Multi-Shot Bill & Warranty", "Serial / IMEI OCR")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(padding)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Smart Capture", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Surface(shape = CircleShape, color = EmeraldBadgeBg, border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))) {
                Text("🛡️ Fraud Shield Active", color = EmeraldPrimary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }

        // Viewfinder Frame
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardDark,
            border = BorderStroke(2.dp, EmeraldPrimary.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().height(290.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(68.dp).clip(CircleShape).background(EmeraldBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.QrCodeScanner, null, tint = EmeraldPrimary, modifier = Modifier.size(36.dp))
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(selectedMode, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Offline OCR + QR + Serial/IMEI detector.\nDuplicate invoices are automatically blocked.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Mode Switcher Pills
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEach { m ->
                val active = selectedMode == m
                Surface(
                    onClick = { selectedMode = m },
                    shape = CircleShape,
                    color = if (active) EmeraldPrimary else CardDark,
                    border = BorderStroke(1.dp, if (active) EmeraldPrimary else CardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = m.substringBefore(" "),
                        color = if (active) Color.White else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }

        // Action Buttons Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onPickBillPhoto,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Icon(Icons.Default.CameraAlt, null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scan / Pick Bill", color = Color.White, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenLockScreenVoice,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EmeraldPrimary),
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Icon(Icons.Default.Mic, null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Voice Entry", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
            }
        }

        TextButton(onClick = onQuickAddEntry) {
            Text("+ Manual Entry with Warranty Guard", color = TextSecondary, fontSize = 13.sp)
        }
    }
}
