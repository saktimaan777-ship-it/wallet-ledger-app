package com.lifeos.vault.ui.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

data class LocalAccountItem(
    val id: String,
    val nameWithDigits: String,
    val balance: Double,
    val isBankOrUpi: Boolean,
    val dueTag: String? = null
)

private fun loadSavedAccounts(context: Context): List<LocalAccountItem> {
    val prefs = context.getSharedPreferences("wallet_ledger_accounts", Context.MODE_PRIVATE)
    val raw = prefs.getString("accounts_json", null)
    if (raw.isNullOrBlank()) {
        return listOf(
            LocalAccountItem("1", "Kotak Mahindra Bank (XX4512)", 18400.0, true, null),
            LocalAccountItem("2", "State Bank of India (XX8910)", 4250.0, true, null),
            LocalAccountItem("3", "HDFC Millennia Card (XX3301)", 4200.0, false, "Due: 20th Jan"),
            LocalAccountItem("4", "Physical Cash Wallet", 2200.0, false, null)
        )
    }
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            LocalAccountItem(
                id = o.optString("id", i.toString()),
                nameWithDigits = o.optString("name", "Account"),
                balance = o.optDouble("balance", 0.0),
                isBankOrUpi = o.optBoolean("isBank", true),
                dueTag = o.optString("due", "").ifBlank { null }
            )
        }
    }.getOrDefault(emptyList())
}

private fun persistAccounts(context: Context, list: List<LocalAccountItem>) {
    val arr = JSONArray()
    list.forEach { acc ->
        arr.put(JSONObject().apply {
            put("id", acc.id)
            put("name", acc.nameWithDigits)
            put("balance", acc.balance)
            put("isBank", acc.isBankOrUpi)
            put("due", acc.dueTag ?: "")
        })
    }
    context.getSharedPreferences("wallet_ledger_accounts", Context.MODE_PRIVATE)
        .edit().putString("accounts_json", arr.toString()).apply()
}

@Composable
fun WalletsAndAccountsScreen(
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val accounts = remember { mutableStateListOf<LocalAccountItem>().apply { addAll(loadSavedAccounts(context)) } }

    var showAddDialog by remember { mutableStateOf(false) }
    var newBankName by remember { mutableStateOf("") }
    var newLast4 by remember { mutableStateOf("") }
    var newBalance by remember { mutableStateOf("") }
    var newIsBank by remember { mutableStateOf(true) }

    var editingAccount by remember { mutableStateOf<LocalAccountItem?>(null) }
    var editName by remember { mutableStateOf("") }
    var editBalance by remember { mutableStateOf("") }

    val liquidTotal = accounts.filter { it.isBankOrUpi || it.dueTag == null }.sumOf { it.balance }.toInt()
    val cardDueTotal = accounts.filter { !it.isBankOrUpi && it.dueTag != null }.sumOf { it.balance }.toInt()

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
                            Text("₹$liquidTotal", color = EmeraldPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        VerticalDivider(modifier = Modifier.height(44.dp), color = CardBorder)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Credit Card Due", color = DangerRed, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("₹$cardDueTotal", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Home, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bank & UPI Linked Accounts", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            items(accounts.filter { it.isBankOrUpi }, key = { it.id }) { acc ->
                AccountCardRow(acc) {
                    editingAccount = acc
                    editName = acc.nameWithDigits
                    editBalance = acc.balance.toInt().toString()
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Credit Cards & Wallets", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            items(accounts.filter { !it.isBankOrUpi }, key = { it.id }) { acc ->
                AccountCardRow(acc) {
                    editingAccount = acc
                    editName = acc.nameWithDigits
                    editBalance = acc.balance.toInt().toString()
                }
            }
            item {
                Text(
                    text = "Tap any account card to update balance or delete.\n🔒 No bank login or UPI PIN required.",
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = newIsBank, onClick = { newIsBank = true }, label = { Text("Bank / UPI") })
                            FilterChip(selected = !newIsBank, onClick = { newIsBank = false }, label = { Text("Card / Cash") })
                        }
                        OutlinedTextField(value = newBankName, onValueChange = { newBankName = it }, label = { Text("Bank / Wallet Name") }, singleLine = true)
                        OutlinedTextField(value = newLast4, onValueChange = { if (it.length <= 4) newLast4 = it }, label = { Text("Last 4 Digits (Optional)") }, singleLine = true)
                        OutlinedTextField(
                            value = newBalance,
                            onValueChange = { newBalance = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Balance / Due (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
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
                                        balance = newBalance.toDoubleOrNull() ?: 0.0,
                                        isBankOrUpi = newIsBank,
                                        dueTag = if (!newIsBank && newBankName.contains("card", true)) "Card Due" else null
                                    )
                                )
                                persistAccounts(context, accounts)
                                newBankName = ""; newLast4 = ""; newBalance = ""
                                showAddDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) { Text("Save Label", color = Color.White, fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = TextSecondary) } }
            )
        }

        editingAccount?.let { target ->
            AlertDialog(
                onDismissRequest = { editingAccount = null },
                containerColor = CardDark,
                title = { Text("Manage Account", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Account Label") }, singleLine = true)
                        OutlinedTextField(
                            value = editBalance,
                            onValueChange = { editBalance = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Current Balance (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val idx = accounts.indexOfFirst { it.id == target.id }
                            if (idx != -1) {
                                accounts[idx] = target.copy(
                                    nameWithDigits = editName.ifBlank { target.nameWithDigits },
                                    balance = editBalance.toDoubleOrNull() ?: target.balance
                                )
                                persistAccounts(context, accounts)
                            }
                            editingAccount = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) { Text("Update", color = Color.White, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            accounts.removeAll { it.id == target.id }
                            persistAccounts(context, accounts)
                            editingAccount = null
                        }) { Text("Delete", color = DangerRed) }
                        TextButton(onClick = { editingAccount = null }) { Text("Cancel", color = TextSecondary) }
                    }
                }
            )
        }
    }
}

@Composable
private fun AccountCardRow(acc: LocalAccountItem, onClick: () -> Unit) {
    val sub = if (acc.dueTag != null) "Used: ₹${acc.balance.toInt()}" else "Balance: ₹${acc.balance.toInt()}"
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardDark,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (acc.isBankOrUpi) Icons.Default.Home else Icons.Default.AccountCircle,
                        null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(acc.nameWithDigits, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(sub, color = TextSecondary, fontSize = 12.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (acc.dueTag != null) {
                    Text(acc.dueTag, color = Color(0xFFF59E0B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Surface(shape = CircleShape, color = EmeraldBadgeBg) {
                        Text("Active", color = EmeraldPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSecondary)
            }
        }
    }
}
