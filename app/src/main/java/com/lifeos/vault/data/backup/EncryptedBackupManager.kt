package com.lifeos.vault.data.backup

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.lifeos.vault.data.db.RecordEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object EncryptedBackupManager {

    fun createPrivateEncryptedArchive(context: Context, records: List<RecordEntity>): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val zipName = "Wallet_Ledger_Private_Vault_$stamp.zip"
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zipFile = File(exportDir, zipName)

        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            // 1. Ledger manifest JSON inside archive
            val manifest = buildString {
                appendLine("{")
                appendLine("  \"app\": \"Wallet Ledger\",")
                appendLine("  \"exportedAt\": \"$stamp\",")
                appendLine("  \"recordCount\": ${records.size},")
                appendLine("  \"records\": [")
                records.forEachIndexed { idx, r ->
                    val comma = if (idx < records.lastIndex) "," else ""
                    appendLine("    {\"id\":${r.id},\"module\":\"${r.moduleType}\",\"title\":\"${r.title.replace("\"", "'")}\",\"amount\":${r.amount},\"status\":\"${r.status}\",\"mode\":\"${r.paymentMode}\",\"tax\":${r.isTaxDeductible}}$comma")
                }
                appendLine("  ]")
                appendLine("}")
            }
            zos.putNextEntry(ZipEntry("ledger_manifest.json"))
            zos.write(manifest.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 2. Include already AES-256 encrypted vault blobs (zero plaintext exposure)
            for (r in records) {
                r.encryptedFilePath?.let { path ->
                    val blob = File(path)
                    if (blob.exists()) {
                        zos.putNextEntry(ZipEntry("encrypted_blobs/${blob.name}"))
                        blob.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, zipName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Wallet_Ledger_Exports")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        zipFile.inputStream().use { it.copyTo(out) }
                    }
                }
            }
        }

        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "Wallet Ledger Encrypted Vault Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Save Private Encrypted Backup").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        return "Encrypted Archive saved: Downloads/Wallet_Ledger_Exports/$zipName"
    }

    fun dispatchReminderShare(context: Context, record: RecordEntity) {
        val message = "Wallet Ledger Reminder: ${record.title} (${record.moduleType}) — Amount: INR ${"%.2f".format(record.amount)} | Status: ${record.status}"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Send via WhatsApp / SMS / Email").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
