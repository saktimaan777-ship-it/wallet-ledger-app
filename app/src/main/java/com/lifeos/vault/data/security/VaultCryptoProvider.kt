package com.lifeos.vault.data.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class EncryptedDocumentPair(
    val fullEncryptedPath: String,
    val thumbEncryptedPath: String
)

interface VaultCryptoProvider {
    suspend fun warmUpKeystore()
    suspend fun encryptImageUriToVault(uri: Uri): EncryptedDocumentPair
    suspend fun encryptStreamToVault(inputStream: InputStream, extension: String): String
    fun openDecryptedStream(encryptedFilePath: String): InputStream
    fun deleteEncryptedFile(encryptedFilePath: String?): Boolean
    fun getEncryptionAlgorithmLabel(): String
}

class HardwareKeystoreVaultProvider(
    private val context: Context
) : VaultCryptoProvider {

    private val vaultDir: File by lazy {
        File(context.filesDir, "secure_vault_blobs").apply {
            if (!exists()) mkdirs()
        }
    }

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    override suspend fun warmUpKeystore() = withContext(Dispatchers.IO) {
        // Trigger lazy Hardware Keystore / StrongBox binding off the main thread
        masterKey.toString()
        Unit
    }

    override suspend fun encryptImageUriToVault(uri: Uri): EncryptedDocumentPair =
        withContext(Dispatchers.IO) {
            val docId = UUID.randomUUID().toString()
            val fullFile = File(vaultDir, "${docId}_full.enc")
            val thumbFile = File(vaultDir, "${docId}_thumb.enc")

            // Hardware-accelerated downsampling via ImageDecoder (avoids loading raw multi-MB bitmaps into RAM)
            val fullSource = ImageDecoder.createSource(context.contentResolver, uri)
            val fullBitmap = ImageDecoder.decodeBitmap(fullSource) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxDim = maxOf(info.size.width, info.size.height)
                if (maxDim > 1440) {
                    val scale = 1440f / maxDim.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }

            try {
                openEncryptedOutputStream(fullFile).use { out ->
                    compressWebpCompat(fullBitmap, quality = 72, out = out)
                }

                val thumbSource = ImageDecoder.createSource(context.contentResolver, uri)
                val thumbBitmap = ImageDecoder.decodeBitmap(thumbSource) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = maxOf(info.size.width, info.size.height)
                    if (maxDim > 240) {
                        val scale = 240f / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
                try {
                    openEncryptedOutputStream(thumbFile).use { out ->
                        compressWebpCompat(thumbBitmap, quality = 60, out = out)
                    }
                } finally {
                    thumbBitmap.recycle()
                }
            } finally {
                fullBitmap.recycle()
            }

            EncryptedDocumentPair(
                fullEncryptedPath = fullFile.absolutePath,
                thumbEncryptedPath = thumbFile.absolutePath
            )
        }

    override suspend fun encryptStreamToVault(
        inputStream: InputStream,
        extension: String
    ): String = withContext(Dispatchers.IO) {
        val targetFile = File(vaultDir, "${UUID.randomUUID()}_${extension}.enc")
        inputStream.use { input ->
            openEncryptedOutputStream(targetFile).use { cipherOut ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    cipherOut.write(buffer, 0, read)
                }
                cipherOut.flush()
            }
        }
        targetFile.absolutePath
    }

    override fun openDecryptedStream(encryptedFilePath: String): InputStream {
        val file = File(encryptedFilePath)
        val encryptedFile = EncryptedFile.Builder(
            context.applicationContext,
            file,
            masterKey,
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()
        return encryptedFile.openFileInput()
    }

    override fun deleteEncryptedFile(encryptedFilePath: String?): Boolean {
        if (encryptedFilePath.isNullOrBlank()) return false
        val file = File(encryptedFilePath)
        return if (file.exists()) file.delete() else false
    }

    override fun getEncryptionAlgorithmLabel(): String =
        "AES256_GCM_HKDF_4KB (Android Hardware Keystore)"

    private fun openEncryptedOutputStream(targetFile: File): OutputStream {
        if (targetFile.exists()) targetFile.delete()
        val encryptedFile = EncryptedFile.Builder(
            context.applicationContext,
            targetFile,
            masterKey,
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()
        return encryptedFile.openFileOutput()
    }

    @Suppress("DEPRECATION")
    private fun compressWebpCompat(bitmap: Bitmap, quality: Int, out: OutputStream) {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality, out)
    }
}
