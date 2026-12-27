package com.lifeos.vault.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class LocalAccountItem(
    val id: String,
    val nameWithDigits: String,
    val subtitle: String,
    val isBankOrUpi: Boolean,
    val isActiveBadge: Boolean = false,
    val rightTag: String? = null,
    val icon: ImageVector
)

@Composable
fun WalletsAndAccountsScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val accounts = remember {
        mutableStateListOf(
            LocalAccountItem("1", "Kotak Mahindra Bank (XX4512)", "Auto-tracked via SMS • Balance: ₹18,400", true, true, null, Icons.Default.AccountBalance),
            LocalAccountItem("2", "State Bank of India (XX8910)", "Auto-tracked via SMS • Balance: ₹4,250", true, true, null, Icons.Default.AccountBalance),
            LocalAccountItem("3", "HDFC Millennia Card (XX3301)", "Limit: ₹1,00,000 • Used: ₹4,200", false, false, "Due: 20th Jan", Icons.Default.CreditCard),
            LocalAccountItem("4", "Physical Cash Wallet", "Manual & Voice Entry • Balance: ₹2,200", false, false, null, Icons.Default.AccountBalanceWallet)
        )
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var newBankName by remember { mutableStateOf("") }
    var newLast4 by remember { mutableStateOf("") }
    var newBalance by remember { mutableStateOf("") }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary) }
                    Text("Wallets &\nAccounts", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
                }
                Surface(shape = CircleShape, color = EmeraldBadgeBg, border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))) {
                    Text("🔒 Offline Local Labels", color = EmeraldPrimary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        bottomBar = bottomBar
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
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
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Liquid Balance", color = EmeraldPrimary, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("₹24,850", color = EmeraldPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        VerticalDivider(modifier = Modifier.height(44.dp), color = CardBorder)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Credit Card Due", color = DangerRed, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("₹4,200", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalance, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bank & UPI Linked Accounts", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            items(accounts.filter { it.isBankOrUpi }) { acc -> AccountCardRow(acc) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CreditCard, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Credit Cards & Wallets", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            items(accounts.filter { !it.isBankOrUpi }) { acc -> AccountCardRow(acc) }
            item {
                Text(
                    text = "🔒 No bank login or UPI PIN required. Balances update locally via SMS labels.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = CardDark,
                title = { Text("Add Offline Bank / Wallet Label", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = newBankName, onValueChange = { newBankName = it }, label = { Text("Bank / Wallet Name") }, singleLine = true)
                        OutlinedTextField(value = newLast4, onValueChange = { if (it.length <= 4) newLast4 = it }, label = { Text("Last 4 Digits (e.g. 7812)") }, singleLine = true)
                        OutlinedTextField(value = newBalance, onValueChange = { newBalance = it }, label = { Text("Opening Balance (₹)") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newBankName.isNotBlank()) {
                                val suffix = if (newLast4.isNotBlank()) " (XX$newLast4)" else ""
                                accounts.add(
                                    LocalAccountItem(
                                        id = System.currentTimeMillis().toString(),
                                        nameWithDigits = "$newBankName$suffix",
                                        subtitle = "Auto-tracked via SMS • Balance: ₹${newBalance.ifBlank { "0" }}",
                                        isBankOrUpi = true,
                                        isActiveBadge = true,
                                        icon = Icons.Default.AccountBalance
                                    )
                                )
                                newBankName = ""; newLast4 = ""; newBalance = ""
                                showAddDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) { Text("Save Label", color = Color.White, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = TextSecondary) }
                }
            )
        }
    }
}

@Composable
fun AccountCardRow(acc: LocalAccountItem) {
    Surface(shape = RoundedCornerShape(14.dp), color = CardDark, border = BorderStroke(1.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldBadgeBg),
                contentAlignment = Alignment.Center
            ) { Icon(acc.icon, null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp)) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(acc.nameWithDigits, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(3.dp))
                Text(acc.subtitle, color = TextSecondary, fontSize = 11.sp)
            }
            if (acc.isActiveBadge) {
                Surface(shape = CircleShape, color = EmeraldBadgeBg) {
                    Text("Active", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (acc.rightTag != null) {
                Text(acc.rightTag, color = TextSecondary, fontSize = 11.sp)
                Spacer(modifier = Modifier.width(4.dp))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
        }
    }
}
