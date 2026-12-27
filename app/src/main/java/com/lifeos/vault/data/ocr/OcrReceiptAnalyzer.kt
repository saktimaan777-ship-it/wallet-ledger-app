package com.lifeos.vault.data.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.regex.Pattern
import kotlin.coroutines.resume

data class OcrClassificationResult(
    val isFinancialBill: Boolean,
    val moduleType: String,
    val status: String,
    val title: String,
    val merchant: String,
    val detectedAmount: Double,
    val rawSnippet: String
)

object OcrReceiptAnalyzer {
    private val billKeywords = listOf(
        "total", "invoice", "receipt", "gst", "cgst", "sgst", "tax",
        "paid", "amount", "mrp", "subtotal", "cash memo", "upi", "inr", "rs.", "₹"
    )

    suspend fun analyzeImageUri(context: Context, uri: Uri): OcrClassificationResult {
        val rawText = extractText(context, uri)
        if (rawText.isBlank()) {
            return OcrClassificationResult(
                isFinancialBill = false,
                moduleType = "VAULT_DOC",
                status = "UNVERIFIED",
                title = "Encrypted Photo / Document",
                merchant = "Vault Storage",
                detectedAmount = 0.0,
                rawSnippet = ""
            )
        }

        val lower = rawText.lowercase(Locale.ROOT)
        val keywordHits = billKeywords.count { lower.contains(it) }
        val amount = extractLargestLikelyTotal(rawText)
        val isBill = keywordHits >= 2 || (keywordHits >= 1 && amount > 0.0)

        val lines = rawText.lines().map { it.trim() }.filter { it.length in 3..40 }
        val firstLine = lines.firstOrNull { !it.all { ch -> ch.isDigit() || ch == '.' } }

        return if (isBill) {
            OcrClassificationResult(
                isFinancialBill = true,
                moduleType = "BILL",
                status = "SETTLED",
                title = firstLine ?: "Verified Bill / Receipt",
                merchant = firstLine ?: "OCR Receipt",
                detectedAmount = amount,
                rawSnippet = rawText.take(240).replace("\n", " ")
            )
        } else {
            OcrClassificationResult(
                isFinancialBill = false,
                moduleType = "VAULT_DOC",
                status = "UNVERIFIED",
                title = firstLine ?: "Encrypted Non-Bill Photo",
                merchant = "Vault Storage",
                detectedAmount = 0.0,
                rawSnippet = rawText.take(240).replace("\n", " ")
            )
        }
    }

    private fun extractLargestLikelyTotal(text: String): Double {
        val pattern = Pattern.compile("(?:₹|rs\.?|inr|total|amount|paid)[:\s]*([0-9]{1,7}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(text)
        var best = 0.0
        while (matcher.find()) {
            val num = matcher.group(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0
            if (num in 1.0..10_000_000.0 && num > best) best = num
        }
        return best
    }

    private suspend fun extractText(context: Context, uri: Uri): String =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val image = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result.text ?: "")
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume("")
                    }
            }.onFailure {
                if (cont.isActive) cont.resume("")
            }
        }
}
