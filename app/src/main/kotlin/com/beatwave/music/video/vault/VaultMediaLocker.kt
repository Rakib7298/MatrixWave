/**
 * Matrix Wave Player — Encrypted Device-Locked Private Vault Storage & Stream Engine (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.vault

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher

/**
 * In-memory session gate ensuring `vault://` media streams can ONLY be decoded
 * while the user has unlocked the Matrix Wave Player Vault section.
 */
object VaultSessionUnlockGuard {
    @Volatile
    var isUnlocked: Boolean = false
        private set

    fun unlock() {
        isUnlocked = true
    }

    fun lock() {
        isUnlocked = false
    }
}

data class VaultIngestResult(
    val vaultId: String,
    val vaultUri: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val resolution: String?,
    val contentHash: String,
    val originalRemovedFromPublicStorage: Boolean,
    val pendingSystemDeleteIntent: IntentSender? = null,
)

/**
 * Encrypts & isolates private Vault media inside app-private `filesDir/matrix_vault`
 * with `.nomedia` + per-device 256-bit keystream encryption (`vault://<vaultId>`),
 * removing the public MediaStore copy so it is invisible to the device Gallery
 * and all external media players until explicitly unlocked from Matrix Wave Vault.
 */
object VaultMediaLocker {

    private const val VAULT_DIR = "matrix_vault"
    private const val PREF_NAME = "matrix_vault_keystore"
    private const val PREF_KEY = "vault_master_key_hex"
    private const val HEADER_MAGIC = "MVLT02" // 6 bytes magic

    fun isVaultUri(uri: String?): Boolean = uri?.startsWith("vault://") == true

    fun extractVaultId(vaultUri: String): String =
        vaultUri.removePrefix("vault://").substringBefore('?').trim()

    fun vaultFile(context: Context, vaultId: String): File {
        val dir = File(context.applicationContext.filesDir, VAULT_DIR).apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }
        return File(dir, "$vaultId.mvault")
    }

    @Synchronized
    private fun getOrCreateMasterKey(context: Context): ByteArray {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(PREF_KEY, null)
        if (!existing.isNullOrBlank() && existing.length == 64) {
            return existing.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        }
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val hex = key.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(PREF_KEY, hex).apply()
        return key
    }

    /**
     * Derives a deterministic per-file 256-bit keystream pad and applies random-access
     * stream XOR/keystream encryption soExoPlayer can seek instantly to any byte offset
     * without ever writing plaintext to disk.
     */
    internal fun deriveBlockPad(masterKey: ByteArray, vaultIdBytes: ByteArray, blockIndex: Long): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(masterKey)
        digest.update(vaultIdBytes)
        for (shift in 56 downTo 0 step 8) {
            digest.update(((blockIndex ushr shift) and 0xFF).toByte())
        }
        return digest.digest()
    }

    internal fun transformBytesInPlace(
        masterKey: ByteArray,
        vaultIdBytes: ByteArray,
        fileOffset: Long,
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ) {
        var pos = 0
        var lastBlockIdx = -1L
        var currentPad = ByteArray(0)
        while (pos < length) {
            val streamPos = fileOffset + pos
            val blockIdx = streamPos ushr 5 // 32-byte SHA-256 blocks
            val inBlock = (streamPos and 31L).toInt()
            if (blockIdx != lastBlockIdx) {
                currentPad = deriveBlockPad(masterKey, vaultIdBytes, blockIdx)
                lastBlockIdx = blockIdx
            }
            val chunk = minOf(32 - inBlock, length - pos)
            for (i in 0 until chunk) {
                buffer[offset + pos + i] = (buffer[offset + pos + i].toInt() xor currentPad[inBlock + i].toInt()).toByte()
            }
            pos += chunk
        }
    }

    suspend fun lockLocalMediaToVault(
        context: Context,
        sourceUriStr: String,
        vaultId: String,
        removeOriginalFromDevice: Boolean = true,
    ): Result<VaultIngestResult> = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val srcUri = Uri.parse(sourceUriStr)
            val masterKey = getOrCreateMasterKey(appCtx)
            val vaultIdBytes = vaultId.toByteArray(Charsets.UTF_8)
            val outFile = vaultFile(appCtx, vaultId)

            // Extract metadata before removing source
            var durationMs = 0L
            var resolution: String? = null
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(appCtx, srcUri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                if (w > 0 && h > 0) resolution = "${w}x${h}"
            }
            runCatching { retriever.release() }

            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            appCtx.contentResolver.openInputStream(srcUri)?.use { input ->
                outFile.outputStream().use { out ->
                    out.write(HEADER_MAGIC.toByteArray(Charsets.US_ASCII))
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        digest.update(buf, 0, read)
                        transformBytesInPlace(masterKey, vaultIdBytes, totalBytes, buf, 0, read)
                        out.write(buf, 0, read)
                        totalBytes += read
                    }
                }
            } ?: error("Cannot read source media for vault locking")

            if (totalBytes <= 0L) {
                outFile.delete()
                error("Source media is empty")
            }

            val contentHash = digest.digest().joinToString("") { "%02x".format(it) }

            var removed = false
            var deleteIntent: IntentSender? = null
            if (removeOriginalFromDevice) {
                val removal = tryDeletePublicMedia(appCtx, srcUri)
                removed = removal.first
                deleteIntent = removal.second
            }

            VaultIngestResult(
                vaultId = vaultId,
                vaultUri = "vault://$vaultId",
                sizeBytes = totalBytes,
                durationMs = durationMs,
                resolution = resolution,
                contentHash = contentHash,
                originalRemovedFromPublicStorage = removed,
                pendingSystemDeleteIntent = deleteIntent,
            )
        }
    }

    private fun tryDeletePublicMedia(context: Context, uri: Uri): Pair<Boolean, IntentSender?> {
        if (uri.scheme == "file") {
            val f = File(uri.path ?: return false to null)
            val deleted = f.delete()
            if (deleted) {
                MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
            }
            return deleted to null
        }
        return try {
            val deletedRows = context.contentResolver.delete(uri, null, null)
            if (deletedRows > 0) {
                true to null
            } else {
                val docDeleted = runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
                docDeleted to null
            }
        } catch (se: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pending = runCatching {
                    MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).intentSender
                }.getOrNull()
                false to pending
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && se is RecoverableSecurityException) {
                false to se.userAction.actionIntent.intentSender
            } else {
                false to null
            }
        } catch (e: Exception) {
            Timber.w(e, "Failed to delete public media copy %s", uri)
            false to null
        }
    }

    /**
     * Decrypts a locked `vault://<vaultId>` file and restores it to public device storage
     * (`Movies/Matrix Wave`) so it becomes visible to the Gallery & external players again.
     */
    suspend fun unlockAndRestoreToDevice(
        context: Context,
        vaultUri: String,
        title: String,
    ): Result<Uri?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isVaultUri(vaultUri)) return@runCatching null
            val appCtx = context.applicationContext
            val vaultId = extractVaultId(vaultUri)
            val lockedFile = vaultFile(appCtx, vaultId)
            if (!lockedFile.exists()) return@runCatching null

            val masterKey = getOrCreateMasterKey(appCtx)
            val vaultIdBytes = vaultId.toByteArray(Charsets.UTF_8)
            val safeName = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "MatrixWave_Restored" } + ".mp4"

            val restoredUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = appCtx.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Matrix Wave")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                    ?: error("Could not create MediaStore entry for restored video")
                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        decryptVaultFileToStream(lockedFile, masterKey, vaultIdBytes, out)
                    } ?: error("Cannot write restored video stream")
                    resolver.update(
                        itemUri,
                        ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) },
                        null,
                        null,
                    )
                    itemUri
                } catch (e: Exception) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    throw e
                }
            } else {
                val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val targetDir = File(moviesDir, "Matrix Wave").apply { mkdirs() }
                val outFile = File(targetDir, safeName)
                outFile.outputStream().use { out ->
                    decryptVaultFileToStream(lockedFile, masterKey, vaultIdBytes, out)
                }
                MediaScannerConnection.scanFile(appCtx, arrayOf(outFile.absolutePath), arrayOf("video/mp4"), null)
                Uri.fromFile(outFile)
            }

            lockedFile.delete()
            restoredUri
        }
    }

    fun deleteEncryptedVaultFile(context: Context, vaultUri: String) {
        if (!isVaultUri(vaultUri)) return
        val vaultId = extractVaultId(vaultUri)
        vaultFile(context, vaultId).delete()
    }

    private fun decryptVaultFileToStream(
        lockedFile: File,
        masterKey: ByteArray,
        vaultIdBytes: ByteArray,
        output: java.io.OutputStream,
    ) {
        lockedFile.inputStream().use { input ->
            val header = ByteArray(HEADER_MAGIC.length)
            val hRead = input.read(header)
            if (hRead != HEADER_MAGIC.length || String(header, Charsets.US_ASCII) != HEADER_MAGIC) {
                error("Invalid vault container header")
            }
            val buf = ByteArray(64 * 1024)
            var offset = 0L
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                transformBytesInPlace(masterKey, vaultIdBytes, offset, buf, 0, read)
                output.write(buf, 0, read)
                offset += read
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun createDataSourceFactory(context: Context): DataSource.Factory =
        DataSource.Factory { VaultStreamDataSource(context.applicationContext) }

    /**
     * In-memory [android.media.MediaDataSource] for [MediaMetadataRetriever] thumbnails
     * inside the unlocked Matrix Wave Vault section.
     */
    fun createAndroidMediaDataSource(context: Context, vaultUri: String): android.media.MediaDataSource? {
        if (!VaultSessionUnlockGuard.isUnlocked || !isVaultUri(vaultUri)) return null
        val appCtx = context.applicationContext
        val vaultId = extractVaultId(vaultUri)
        val file = vaultFile(appCtx, vaultId)
        if (!file.exists()) return null
        val payloadSize = (file.length() - HEADER_MAGIC.length).coerceAtLeast(0L)
        val masterKey = getOrCreateMasterKey(appCtx)
        val vaultIdBytes = vaultId.toByteArray(Charsets.UTF_8)
        val access = runCatching { RandomAccessFile(file, "r") }.getOrNull() ?: return null
        return object : android.media.MediaDataSource() {
            @Synchronized
            override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                if (position >= payloadSize) return -1
                val toRead = minOf(size.toLong(), payloadSize - position).toInt()
                if (toRead <= 0) return 0
                access.seek(HEADER_MAGIC.length + position)
                val read = access.read(buffer, offset, toRead)
                if (read > 0) {
                    transformBytesInPlace(masterKey, vaultIdBytes, position, buffer, offset, read)
                }
                return read
            }

            override fun getSize(): Long = payloadSize

            @Synchronized
            override fun close() {
                runCatching { access.close() }
            }
        }
    }

    /**
     * Media3 [DataSource] capable of random-access decryption of `vault://<vaultId>` streams
     * in memory ONLY when [VaultSessionUnlockGuard.isUnlocked] is active.
     */
    @OptIn(UnstableApi::class)
    private class VaultStreamDataSource(
        private val context: Context,
    ) : BaseDataSource(/* isNetwork = */ false) {

        private var raf: RandomAccessFile? = null
        private var currentUri: Uri? = null
        private var vaultIdBytes: ByteArray = ByteArray(0)
        private var masterKey: ByteArray = ByteArray(0)
        private var bytesRemaining: Long = 0L
        private var logicalPos: Long = 0L
        private var opened = false

        override fun open(dataSpec: DataSpec): Long {
            transferInitializing(dataSpec)
            if (!VaultSessionUnlockGuard.isUnlocked) {
                throw IOException("Vault is locked. Unlock inside Matrix Wave Player Vault to play.")
            }
            val uri = dataSpec.uri
            val vaultId = extractVaultId(uri.toString())
            val file = vaultFile(context, vaultId)
            if (!file.exists()) {
                throw IOException("Locked vault media file not found")
            }

            val access = RandomAccessFile(file, "r")
            val header = ByteArray(HEADER_MAGIC.length)
            if (access.read(header) != HEADER_MAGIC.length || String(header, Charsets.US_ASCII) != HEADER_MAGIC) {
                access.close()
                throw IOException("Corrupted vault media container")
            }

            val payloadSize = (file.length() - HEADER_MAGIC.length).coerceAtLeast(0L)
            val startPos = dataSpec.position.coerceIn(0L, payloadSize)
            access.seek(HEADER_MAGIC.length + startPos)

            raf = access
            currentUri = uri
            vaultIdBytes = vaultId.toByteArray(Charsets.UTF_8)
            masterKey = getOrCreateMasterKey(context)
            logicalPos = startPos
            bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length, payloadSize - startPos)
            } else {
                payloadSize - startPos
            }
            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (bytesRemaining <= 0L) return C.RESULT_END_OF_INPUT
            val access = raf ?: return C.RESULT_END_OF_INPUT
            val toRead = minOf(length.toLong(), bytesRemaining).toInt()
            val read = access.read(buffer, offset, toRead)
            if (read <= 0) return C.RESULT_END_OF_INPUT
            transformBytesInPlace(masterKey, vaultIdBytes, logicalPos, buffer, offset, read)
            logicalPos += read
            bytesRemaining -= read
            bytesTransferred(read)
            return read
        }

        override fun getUri(): Uri? = currentUri

        override fun close() {
            currentUri = null
            try {
                raf?.close()
            } finally {
                raf = null
                if (opened) {
                    opened = false
                    transferEnded()
                }
            }
        }
    }
}
