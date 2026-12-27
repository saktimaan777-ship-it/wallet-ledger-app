package com.lifeos.vault.data.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.lifeos.vault.data.db.MonthlySummaryEntity
import com.lifeos.vault.data.db.RecordEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(val ext: String, val mimeType: String, val label: String) {
    PDF("pdf", "application/pdf", "PDF Statement"),
    EXCEL_CSV("csv", "text/csv", "Excel (CSV)"),
    TEXT("txt", "text/plain", "Text Report")
}

object LedgerExporter {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private val fileStampFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

    fun exportAndShare(
        context: Context,
        format: ExportFormat,
        summary: MonthlySummaryEntity,
        records: List<RecordEntity>
    ): String {
        val fileName = "Wallet_Ledger_${fileStampFmt.format(Date())}.${format.ext}"
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cacheFile = File(exportDir, fileName)

        when (format) {
            ExportFormat.PDF -> writePdf(cacheFile, summary, records)
            ExportFormat.EXCEL_CSV -> writeExcelCsv(cacheFile, records)
            ExportFormat.TEXT -> writeText(cacheFile, summary, records)
        }

        // Also copy to public Downloads/Wallet_Ledger_Exports so user can open directly in Files/Excel/PDF viewer
        saveCopyToDownloads(context, cacheFile, fileName, format.mimeType)

        val shareUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "Wallet Ledger Export ($fileName)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export ${format.label}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return "Saved to Downloads/Wallet_Ledger_Exports/$fileName"
    }

    private fun writePdf(file: File, summary: MonthlySummaryEntity, records: List<RecordEntity>) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
        }

        var y = 44f
        canvas.drawText("Wallet Ledger — Offline Financial Statement", 36f, y, titlePaint)
        y += 22f
        canvas.drawText(
            "Month: ${summary.yearMonth} | Spend: INR ${"\%.2f".format(summary.totalSpend)} ert{} Income: INR ${"%.2f".format(summary.totalIncome)} | Pending Credit: INR ${"%.2f".format(summary.pendingUdhar)}",
            36f, y, headerPaint
        )
        y += 24f
        canvas.drawText("Date                 Type         Status        Amount (INR)   Title", 36f, y, headerPaint)
        y += 14f

        for (rec in records) {
            if (y > 800f) {
                doc.finishPage(page)
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = 44f
            }
            val dt = dateFmt.format(Date(rec.timestamp))
            val row = String.format(
                Locale.US,
                "%-18s %-12s %-13s %10.2f   %s",
                dt,
                rec.moduleType.take(11),
                rec.status.take(12),
                rec.amount,
                rec.title.take(28)
            )
            canvas.drawText(row, 36f, y, bodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }

    private fun writeExcelCsv(file: File, records: List<RecordEntity>) {
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens columns & currency cleanly
        sb.append('﻿')
        sb.append("ID,Date,Type,Status,Title,Merchant_Or_Person,Amount_INR,Payment_Mode\n")
        for (r in records) {
            val dt = dateFmt.format(Date(r.timestamp))
            val cleanTitle = "\"${r.title.replace("\"", "'")}\""
            val cleanMerchant = "\"${r.merchantOrPerson.replace("\"", "'")}\""
            sb.append("${r.id},$dt,${r.moduleType},${r.status},$cleanTitle,$cleanMerchant,${"\%.2f".format(r.amount)},${r.paymentMode}\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun writeText(file: File, summary: MonthlySummaryEntity, records: List<RecordEntity>) {
        val sb = StringBuilder()
        sb.append("=== WALLET LEDGER REPORT (${summary.yearMonth}) ===\n")
        sb.append("Total Spend: INR ${"%.2f".format(summary.totalSpend)}\n")
        sb.append("Total Income: INR ${"%.2f".format(summary.totalIncome)}\n")
        sb.append("Cash Balance: INR ${"%.2f".format(summary.cashBalance)}\n")
        sb.append("Pending Credit: INR ${"%.2f".format(summary.pendingUdhar)}\n")
        sb.append("------------------------------------------\n")
        for (r in records) {
            val dt = dateFmt.format(Date(r.timestamp))
            sb.append("[$dt] ${r.moduleType} (${r.status}) - ${r.title}: INR${"%.2f".format(r.amount)}\n")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun saveCopyToDownloads(context: Context, srcFile: File, fileName: String, mimeType: String) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Wallet_Ledger_Exports")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        srcFile.inputStream().use { it.copyTo(out) }
                    }
                }
            }
        }
    }
}
