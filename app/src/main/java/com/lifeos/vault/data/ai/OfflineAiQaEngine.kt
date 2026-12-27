package com.lifeos.vault.data.ai

import com.lifeos.vault.data.db.LifeOsDao
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.RecordEntity
import java.util.Locale

object OfflineAiQaEngine {

    suspend fun answerQuery(
        rawQuestion: String,
        summary: MonthlySummaryEntity,
        records: List<RecordEntity>,
        dao: LifeOsDao
    ): String {
        val q = rawQuestion.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return "Enter a keyword or question (e.g., fuel, credit, tax, expiring, refund)."

        val now = System.currentTimeMillis()
        val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000

        return when {
            q.contains("fuel") || q.contains("petrol") || q.contains("diesel") -> {
                val fuelRecs = records.filter { it.moduleType == "FUEL" || it.title.lowercase().contains("fuel") }
                "Fuel Log (${fuelRecs.size} entries): Total INR ${"%.2f".format(fuelRecs.sumOf { it.amount })}"
            }
            q.contains("udhar") || q.contains("credit") || q.contains("loan") -> {
                val pending = records.filter { it.status == "PENDING_UDHAR" || it.moduleType == "UDHAR" }
                "Pending Credit/Udhar (${pending.size} entries): INR ${"%.2f".format(pending.sumOf { it.amount })}"
            }
            q.contains("tax") || q.contains("deductible") -> {
                val taxRecs = records.filter { it.isTaxDeductible }
                "Tax-Deductible Bills (${taxRecs.size} items): Total INR ${"%.2f".format(taxRecs.sumOf { it.amount })}"
            }
            q.contains("expir") || q.contains("warranty") || q.contains("medicine") || q.contains("voucher") -> {
                val exp = records.filter { it.expiryOrDueTimestamp != null && it.expiryOrDueTimestamp <= now + thirtyDaysMs }
                "Expiring within 30 days: ${exp.size} items (${exp.take(3).joinToString { it.title }})"
            }
            q.contains("refund") || q.contains("return") -> {
                val ref = records.filter { it.status == "PENDING_REFUND" || it.status == "REFUNDED" }
                "Refunds (${ref.size} records): Total INR ${"%.2f".format(ref.sumOf { it.amount })}"
            }
            q.contains("spend") || q.contains("balance") || q.contains("summary") -> {
                "Month ${summary.yearMonth}: Spend INR ${summary.totalSpend.toInt()}, Income INR ${summary.totalIncome.toInt()}, Cash INR ${summary.cashBalance.toInt()}, Pending Credit INR ${summary.pendingUdhar.toInt()}"
            }
            else -> {
                val ftsHits = runCatching { dao.searchRecordsFts("${q.replace("\"", "")}*") }.getOrDefault(emptyList())
                val hits = if (ftsHits.isNotEmpty()) ftsHits else records.filter {
                    it.title.lowercase().contains(q) || it.merchantOrPerson.lowercase().contains(q) || it.moduleType.lowercase().contains(q)
                }
                if (hits.isEmpty()) {
                    "No matching records found for '$rawQuestion'."
                } else {
                    "Found ${hits.size} matching records (Total INR ${"%.2f".format(hits.sumOf { it.amount })}): " +
                        hits.take(3).joinToString("; ") { "${it.title} (INR ${it.amount.toInt()})" }
                }
            }
        }
    }
}
