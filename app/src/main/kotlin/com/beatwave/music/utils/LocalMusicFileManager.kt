/**
 * Matrix Wave Player — Advanced Local Storage Music File Manager (Copy, Move & Delete) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.net.toUri
import com.beatwave.music.db.MusicDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.Locale

enum class LocalFileOperation {
    COPY,
    MOVE,
    DELETE,
}

enum class FileConflictPolicy {
    KEEP_BOTH_RENAME,
    REPLACE,
    SKIP,
}

data class LocalAudioFileInfo(
    val contentUri: String,
    val displayName: String,
    val folderPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val volumeName: String?,
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
)

data class DestinationFolderOption(
    val relativePath: String,
    val displayName: String,
    val songCount: Int,
    val isCurrentFolder: Boolean = false,
    val isPreset: Boolean = false,
)

sealed class LocalFileOpResult {
    data class Success(
        val operation: LocalFileOperation,
        val targetUri: String?,
        val targetPath: String,
        val message: String,
    ) : LocalFileOpResult()

    data class NeedsSystemConfirmation(
        val operation: LocalFileOperation,
        val intentSender: IntentSender,
        val pendingDeleteUri: Uri,
        val sourceSongId: String,
        val copiedTargetUri: String? = null,
        val targetPath: String = "",
    ) : LocalFileOpResult()

    data class Failure(
        val reason: String,
    ) : LocalFileOpResult()
}

/**
 * Advanced scoped-storage-compliant file operations engine for local audio files.
 *
 * Supports:
 * - **Copy** to any existing music folder, newly created subfolder, or arbitrary SAF tree folder.
 * - **Move** via atomic MediaStore `RELATIVE_PATH` update when owned by this app, or verified
 *   copy-then-delete with Android 10/11+ native system delete confirmation (`createDeleteRequest`).
 * - **Delete** permanently from device storage (with automatic Room DB + `LocalFolderIndex` sync)
 *   or library-only removal.
 */
object LocalMusicFileManager {

    private val AUDIO_SCOPED_ROOTS = setOf(
        "Music",
        "Podcasts",
        "Audiobooks",
        "Ringtones",
        "Alarms",
        "Notifications",
        "Recordings",
    )

    private val STANDARD_PRESET_FOLDERS = listOf(
        "Music",
        "Music/Favorites",
        "Music/Matrix Wave",
        "Podcasts",
        "Ringtones",
        "Download/Music",
    )

    // -------------------------------------------------------------------------
    // Pure, unit-testable path / filename / MIME helpers
    // -------------------------------------------------------------------------

    /**
     * Normalizes a user-supplied or MediaStore relative folder path into a clean, safe
     * Scoped Storage relative path without leading/trailing slashes or path traversal segments.
     *
     * Bare folder names like `"Bollywood"` automatically resolve under `"Music/Bollywood"` so
     * MediaStore.Audio.Media accepts them on Android 10-16.
     */
    fun normalizeRelativeAudioFolder(rawInput: String): String {
        val cleanedSegments = rawInput
            .replace('\\', '/')
            .split('/')
            .map { sanitizeFolderSegment(it) }
            .filter { it.isNotEmpty() && it != "." && it != ".." }

        if (cleanedSegments.isEmpty()) return "Music"

        val first = cleanedSegments.first()
        val matchedAudioRoot = AUDIO_SCOPED_ROOTS.firstOrNull { it.equals(first, ignoreCase = true) }
        if (matchedAudioRoot != null) {
            return (listOf(matchedAudioRoot) + cleanedSegments.drop(1)).joinToString("/")
        }
        if (first.equals("Download", ignoreCase = true) || first.equals("Downloads", ignoreCase = true)) {
            return (listOf("Download") + cleanedSegments.drop(1)).joinToString("/")
        }
        return (listOf("Music") + cleanedSegments).joinToString("/")
    }

    /** Strips illegal filesystem characters from a single folder name segment. */
    fun sanitizeFolderSegment(segment: String): String =
        segment
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "")
            .trim('.')
            .trim()

    /** True when the normalized path is valid for `MediaStore.Audio.Media.RELATIVE_PATH` on API 29+. */
    fun isValidMediaStoreAudioPath(normalizedPath: String): Boolean {
        val root = normalizedPath.trim('/').substringBefore('/')
        return AUDIO_SCOPED_ROOTS.any { it.equals(root, ignoreCase = true) }
    }

    /** True when the normalized path targets the public `Download/` directory (API 29+ `MediaStore.Downloads`). */
    fun isDownloadFolderPath(normalizedPath: String): Boolean {
        val root = normalizedPath.trim('/').substringBefore('/')
        return root.equals("Download", ignoreCase = true)
    }

    /** Case-insensitive normalized comparison to detect moving a file into its own current folder. */
    fun isSameFolder(sourceFolder: String, targetFolder: String): Boolean {
        val normA = sourceFolder.replace('\\', '/').trim('/').lowercase(Locale.ROOT)
        val normB = targetFolder.replace('\\', '/').trim('/').lowercase(Locale.ROOT)
        return normA.isNotEmpty() && normA == normB
    }

    /**
     * Generates a non-colliding filename such as `Song (1).mp3`, `Song (2).mp3` when
     * `desiredName` already exists (case-insensitively) in `existingNames`.
     */
    fun resolveUniqueFileName(desiredName: String, existingNames: Set<String>): String {
        val safeDesired = desiredName.trim().ifEmpty { "audio.mp3" }
        val normalizedExisting = existingNames.map { it.lowercase(Locale.ROOT) }.toSet()
        if (safeDesired.lowercase(Locale.ROOT) !in normalizedExisting) return safeDesired

        val dotIdx = safeDesired.lastIndexOf('.')
        val (base, ext) = if (dotIdx > 0 && dotIdx < safeDesired.lastIndex) {
            safeDesired.substring(0, dotIdx) to safeDesired.substring(dotIdx)
        } else {
            safeDesired to ""
        }

        var counter = 1
        while (counter <= 9999) {
            val candidate = "$base ($counter)$ext"
            if (candidate.lowercase(Locale.ROOT) !in normalizedExisting) return candidate
            counter++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    /** Infers standard audio MIME type from file extension with graceful fallback. */
    fun inferAudioMimeType(fileName: String, fallbackMime: String? = null): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "mp3" -> "audio/mpeg"
            "m4a", "mp4" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg", "oga" -> "audio/ogg"
            "opus" -> "audio/opus"
            "aac" -> "audio/aac"
            "wma" -> "audio/x-ms-wma"
            "amr" -> "audio/amr"
            "webm" -> "audio/webm"
            else -> fallbackMime?.takeIf { it.startsWith("audio/", ignoreCase = true) } ?: "audio/mpeg"
        }
    }

    /** Human-readable file size badge (`4.2 MB`, `820 KB`). */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    // -------------------------------------------------------------------------
    // Android MediaStore / SAF file operations
    // -------------------------------------------------------------------------

    /** Reads full MediaStore metadata (name, current folder, size, mime) for a local song URI. */
    suspend fun inspectLocalAudioFile(
        context: Context,
        contentUriStr: String,
    ): LocalAudioFileInfo? = withContext(Dispatchers.IO) {
        val uri = runCatching { contentUriStr.toUri() }.getOrNull() ?: return@withContext null

        if (uri.scheme == "file") {
            val file = File(uri.path ?: return@withContext null)
            if (!file.exists()) return@withContext null
            val parent = file.parentFile?.absolutePath.orEmpty()
            val relFolder = parent.substringAfter("/0/", parent).trim('/')
            return@withContext LocalAudioFileInfo(
                contentUri = contentUriStr,
                displayName = file.name,
                folderPath = relFolder.ifEmpty { "Music" },
                mimeType = inferAudioMimeType(file.name),
                sizeBytes = file.length(),
                volumeName = null,
                title = file.nameWithoutExtension,
                artist = null,
                album = null,
                durationMs = 0L,
            )
        }

        val projection = buildList {
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(LocalFolderIndex.pathColumn)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.VOLUME_NAME)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val name = cursor.getStringOrNull(MediaStore.Audio.Media.DISPLAY_NAME)
                    ?: "audio_${System.currentTimeMillis()}.mp3"
                val mime = inferAudioMimeType(name, cursor.getStringOrNull(MediaStore.Audio.Media.MIME_TYPE))
                val size = cursor.getLongOrDefault(MediaStore.Audio.Media.SIZE, 0L)
                val title = cursor.getStringOrNull(MediaStore.Audio.Media.TITLE)
                val artist = cursor.getStringOrNull(MediaStore.Audio.Media.ARTIST)
                val album = cursor.getStringOrNull(MediaStore.Audio.Media.ALBUM)
                val duration = cursor.getLongOrDefault(MediaStore.Audio.Media.DURATION, 0L)
                val rawPath = cursor.getStringOrNull(LocalFolderIndex.pathColumn).orEmpty()
                val folderPath = LocalFolderIndex.folderPathOf(rawPath)
                    .substringAfter("/0/", LocalFolderIndex.folderPathOf(rawPath))
                    .trim('/')
                    .ifEmpty { "Music" }
                val volume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getStringOrNull(MediaStore.Audio.Media.VOLUME_NAME)
                } else {
                    null
                }
                LocalAudioFileInfo(
                    contentUri = contentUriStr,
                    displayName = name,
                    folderPath = folderPath,
                    mimeType = mime,
                    sizeBytes = size,
                    volumeName = volume,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = duration,
                )
            }
        }.getOrNull()
    }

    /** Loads all existing device music folders + curated presets for the folder picker. */
    suspend fun loadDestinationFolders(
        context: Context,
        currentFolderPath: String,
    ): List<DestinationFolderOption> = withContext(Dispatchers.IO) {
        val scanned = runCatching { LocalFolderIndex.load(context) }.getOrDefault(emptyList())
        val map = linkedMapOf<String, DestinationFolderOption>()

        for (folder in scanned) {
            val cleanPath = folder.path.substringAfter("/0/", folder.path).trim('/')
            if (cleanPath.isEmpty()) continue
            val key = cleanPath.lowercase(Locale.ROOT)
            map[key] = DestinationFolderOption(
                relativePath = cleanPath,
                displayName = cleanPath.substringAfterLast('/'),
                songCount = folder.songIds.size,
                isCurrentFolder = isSameFolder(currentFolderPath, cleanPath),
                isPreset = false,
            )
        }

        for (preset in STANDARD_PRESET_FOLDERS) {
            val key = preset.lowercase(Locale.ROOT)
            if (key !in map) {
                map[key] = DestinationFolderOption(
                    relativePath = preset,
                    displayName = preset.substringAfterLast('/'),
                    songCount = 0,
                    isCurrentFolder = isSameFolder(currentFolderPath, preset),
                    isPreset = true,
                )
            }
        }

        map.values.sortedWith(
            compareByDescending<DestinationFolderOption> { !it.isPreset && it.songCount > 0 }
                .thenByDescending { it.songCount }
                .thenBy { it.relativePath.lowercase(Locale.ROOT) },
        )
    }

    /** Copies a local audio file into a destination relative folder (e.g. `Music/Favorites`). */
    suspend fun copyLocalAudioToFolder(
        context: Context,
        database: MusicDatabase,
        sourceUriStr: String,
        targetRelativeFolderRaw: String,
        conflictPolicy: FileConflictPolicy = FileConflictPolicy.KEEP_BOTH_RENAME,
        onProgress: (Float) -> Unit = {},
    ): LocalFileOpResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val info = inspectLocalAudioFile(appCtx, sourceUriStr)
            ?: return@withContext LocalFileOpResult.Failure("Source audio file could not be read.")
        val targetFolder = normalizeRelativeAudioFolder(targetRelativeFolderRaw)

        try {
            val createdUri = performCopyToMediaStoreOrLegacy(
                context = appCtx,
                sourceUri = sourceUriStr.toUri(),
                info = info,
                targetFolder = targetFolder,
                conflictPolicy = conflictPolicy,
                onProgress = onProgress,
            ) ?: return@withContext LocalFileOpResult.Failure("Skipped — file already exists in $targetFolder")

            LocalFolderIndex.invalidate()
            runCatching { LocalAudioScanner.scanAndInsert(appCtx, database) }

            LocalFileOpResult.Success(
                operation = LocalFileOperation.COPY,
                targetUri = createdUri.toString(),
                targetPath = targetFolder,
                message = "Copied to $targetFolder",
            )
        } catch (e: Exception) {
            Timber.tag("LocalMusicFileManager").e(e, "Copy failed for %s -> %s", sourceUriStr, targetFolder)
            LocalFileOpResult.Failure(e.localizedMessage ?: "Failed to copy audio file.")
        }
    }

    /** Copies a local audio file into any arbitrary device/SD folder selected via SAF (`OpenDocumentTree`). */
    suspend fun copyLocalAudioToTreeUri(
        context: Context,
        database: MusicDatabase,
        sourceUriStr: String,
        treeUri: Uri,
        conflictPolicy: FileConflictPolicy = FileConflictPolicy.KEEP_BOTH_RENAME,
        onProgress: (Float) -> Unit = {},
    ): LocalFileOpResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val info = inspectLocalAudioFile(appCtx, sourceUriStr)
            ?: return@withContext LocalFileOpResult.Failure("Source audio file could not be read.")

        try {
            val targetLabel = readableTreeFolderLabel(treeUri)
            val createdUri = performCopyToSafTree(
                context = appCtx,
                sourceUri = sourceUriStr.toUri(),
                info = info,
                treeUri = treeUri,
                conflictPolicy = conflictPolicy,
                onProgress = onProgress,
            ) ?: return@withContext LocalFileOpResult.Failure("Skipped — file already exists in $targetLabel")

            LocalFolderIndex.invalidate()
            runCatching { LocalAudioScanner.scanAndInsert(appCtx, database) }

            LocalFileOpResult.Success(
                operation = LocalFileOperation.COPY,
                targetUri = createdUri.toString(),
                targetPath = targetLabel,
                message = "Copied to $targetLabel",
            )
        } catch (e: Exception) {
            Timber.tag("LocalMusicFileManager").e(e, "SAF copy failed for %s", sourceUriStr)
            LocalFileOpResult.Failure(e.localizedMessage ?: "Failed to copy to selected folder.")
        }
    }

    /**
     * Moves a local audio file from its existing folder to another folder.
     * 1. Attempts fast atomic MediaStore `RELATIVE_PATH` move when app owns the file.
     * 2. Otherwise safely copies & verifies bytes in the target folder first, then deletes
     *    the original (returning `NeedsSystemConfirmation` on Android 10/11+ if user approval is required).
     */
    suspend fun moveLocalAudioToFolder(
        context: Context,
        database: MusicDatabase,
        sourceUriStr: String,
        targetRelativeFolderRaw: String,
        conflictPolicy: FileConflictPolicy = FileConflictPolicy.KEEP_BOTH_RENAME,
        onProgress: (Float) -> Unit = {},
    ): LocalFileOpResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val info = inspectLocalAudioFile(appCtx, sourceUriStr)
            ?: return@withContext LocalFileOpResult.Failure("Source audio file could not be read.")
        val targetFolder = normalizeRelativeAudioFolder(targetRelativeFolderRaw)

        if (isSameFolder(info.folderPath, targetFolder)) {
            return@withContext LocalFileOpResult.Failure("Song is already in $targetFolder.")
        }

        val srcUri = sourceUriStr.toUri()

        // Fast path: atomic MediaStore RELATIVE_PATH update on API 29+ (works when app owns the item)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            srcUri.scheme == "content" &&
            isValidMediaStoreAudioPath(targetFolder)
        ) {
            val atomicMoved = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "$targetFolder/")
                }
                appCtx.contentResolver.update(srcUri, values, null, null) > 0
            }.getOrDefault(false)

            if (atomicMoved) {
                onProgress(1f)
                LocalFolderIndex.invalidate()
                runCatching { LocalAudioScanner.scanAndInsert(appCtx, database) }
                return@withContext LocalFileOpResult.Success(
                    operation = LocalFileOperation.MOVE,
                    targetUri = sourceUriStr,
                    targetPath = targetFolder,
                    message = "Moved to $targetFolder",
                )
            }
        }

        // Safe Copy-then-Delete path (works universally on Android 10-16 Scoped Storage!)
        val copiedUri = try {
            performCopyToMediaStoreOrLegacy(
                context = appCtx,
                sourceUri = srcUri,
                info = info,
                targetFolder = targetFolder,
                conflictPolicy = conflictPolicy,
                onProgress = { p -> onProgress(p * 0.85f) },
            )
        } catch (e: Exception) {
            return@withContext LocalFileOpResult.Failure(e.localizedMessage ?: "Failed to copy file to $targetFolder.")
        } ?: return@withContext LocalFileOpResult.Failure("Skipped — file already exists in $targetFolder")

        // Delete original now that destination copy is verified intact
        val (deleted, pendingIntent) = tryDeleteStorageUri(appCtx, srcUri)
        if (deleted) {
            onProgress(1f)
            finalizeMovedSongInDb(appCtx, database, sourceUriStr, copiedUri.toString())
            LocalFileOpResult.Success(
                operation = LocalFileOperation.MOVE,
                targetUri = copiedUri.toString(),
                targetPath = targetFolder,
                message = "Moved to $targetFolder",
            )
        } else if (pendingIntent != null) {
            onProgress(0.92f)
            LocalFileOpResult.NeedsSystemConfirmation(
                operation = LocalFileOperation.MOVE,
                intentSender = pendingIntent,
                pendingDeleteUri = srcUri,
                sourceSongId = sourceUriStr,
                copiedTargetUri = copiedUri.toString(),
                targetPath = targetFolder,
            )
        } else {
            // Destination copy exists; scan it so nothing is lost
            LocalFolderIndex.invalidate()
            runCatching { LocalAudioScanner.scanAndInsert(appCtx, database) }
            LocalFileOpResult.Failure("Copied to $targetFolder, but Android blocked deleting the original file.")
        }
    }

    /** Moves a local audio file to any user-selected SAF tree folder (`OpenDocumentTree`). */
    suspend fun moveLocalAudioToTreeUri(
        context: Context,
        database: MusicDatabase,
        sourceUriStr: String,
        treeUri: Uri,
        conflictPolicy: FileConflictPolicy = FileConflictPolicy.KEEP_BOTH_RENAME,
        onProgress: (Float) -> Unit = {},
    ): LocalFileOpResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val info = inspectLocalAudioFile(appCtx, sourceUriStr)
            ?: return@withContext LocalFileOpResult.Failure("Source audio file could not be read.")
        val srcUri = sourceUriStr.toUri()
        val targetLabel = readableTreeFolderLabel(treeUri)

        val copiedUri = try {
            performCopyToSafTree(
                context = appCtx,
                sourceUri = srcUri,
                info = info,
                treeUri = treeUri,
                conflictPolicy = conflictPolicy,
                onProgress = { p -> onProgress(p * 0.85f) },
            )
        } catch (e: Exception) {
            return@withContext LocalFileOpResult.Failure(e.localizedMessage ?: "Failed to copy to $targetLabel.")
        } ?: return@withContext LocalFileOpResult.Failure("Skipped — file already exists in $targetLabel")

        val (deleted, pendingIntent) = tryDeleteStorageUri(appCtx, srcUri)
        if (deleted) {
            onProgress(1f)
            finalizeMovedSongInDb(appCtx, database, sourceUriStr, copiedUri.toString())
            LocalFileOpResult.Success(
                operation = LocalFileOperation.MOVE,
                targetUri = copiedUri.toString(),
                targetPath = targetLabel,
                message = "Moved to $targetLabel",
            )
        } else if (pendingIntent != null) {
            onProgress(0.92f)
            LocalFileOpResult.NeedsSystemConfirmation(
                operation = LocalFileOperation.MOVE,
                intentSender = pendingIntent,
                pendingDeleteUri = srcUri,
                sourceSongId = sourceUriStr,
                copiedTargetUri = copiedUri.toString(),
                targetPath = targetLabel,
            )
        } else {
            LocalFolderIndex.invalidate()
            runCatching { LocalAudioScanner.scanAndInsert(appCtx, database) }
            LocalFileOpResult.Failure("Copied to $targetLabel, but Android blocked deleting the original file.")
        }
    }

    /** Permanently deletes a local audio file from device storage + Room database. */
    suspend fun deleteLocalAudio(
        context: Context,
        database: MusicDatabase,
        songId: String,
    ): LocalFileOpResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val uri = runCatching { songId.toUri() }.getOrNull()
            ?: return@withContext LocalFileOpResult.Failure("Invalid local audio URI.")

        val (deleted, pendingIntent) = tryDeleteStorageUri(appCtx, uri)
        when {
            deleted -> {
                finalizeDeletedSongInDb(appCtx, database, songId)
                LocalFileOpResult.Success(
                    operation = LocalFileOperation.DELETE,
                    targetUri = null,
                    targetPath = "",
                    message = "Deleted from device storage",
                )
            }
            pendingIntent != null -> {
                LocalFileOpResult.NeedsSystemConfirmation(
                    operation = LocalFileOperation.DELETE,
                    intentSender = pendingIntent,
                    pendingDeleteUri = uri,
                    sourceSongId = songId,
                )
            }
            else -> LocalFileOpResult.Failure("Could not delete audio file from storage.")
        }
    }

    /** Removes a local song row from Room DB without touching the physical file on disk. */
    suspend fun removeFromLibraryOnly(
        context: Context,
        database: MusicDatabase,
        songId: String,
    ) = withContext(Dispatchers.IO) {
        finalizeDeletedSongInDb(context.applicationContext, database, songId)
    }

    /** Called after Android's system delete confirmation succeeds for a DELETE operation. */
    suspend fun finalizeDeletedSongInDb(
        context: Context,
        database: MusicDatabase,
        songId: String,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val existing = database.getSongById(songId)
            if (existing != null) {
                database.query { delete(existing.song) }
            }
        }
        LocalFolderIndex.invalidate()
    }

    /** Called after Android's system delete confirmation succeeds for a MOVE operation. */
    suspend fun finalizeMovedSongInDb(
        context: Context,
        database: MusicDatabase,
        oldSongId: String,
        newSongUri: String?,
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val wasLiked = runCatching { database.getSongById(oldSongId)?.song?.liked == true }.getOrDefault(false)
        runCatching {
            val existing = database.getSongById(oldSongId)
            if (existing != null) {
                database.query { delete(existing.song) }
            }
        }
        LocalFolderIndex.invalidate()
        runCatching { LocalAudioScanner.scanAndInsert(appCtx, database) }
        if (wasLiked && !newSongUri.isNullOrBlank()) {
            runCatching {
                val moved = database.getSongById(newSongUri)
                if (moved != null && !moved.song.liked) {
                    database.query { update(moved.song.copy(liked = true)) }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Internal MediaStore / Legacy / SAF stream helpers
    // -------------------------------------------------------------------------

    private fun performCopyToMediaStoreOrLegacy(
        context: Context,
        sourceUri: Uri,
        info: LocalAudioFileInfo,
        targetFolder: String,
        conflictPolicy: FileConflictPolicy,
        onProgress: (Float) -> Unit,
    ): Uri? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val useDownloadsCollection = isDownloadFolderPath(targetFolder)
            val collection = if (useDownloadsCollection) {
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relPathWithSlash = "$targetFolder/"

            val existingItems = queryExistingNamesInRelativePath(context, collection, relPathWithSlash)
            val existingMatch = existingItems[info.displayName.lowercase(Locale.ROOT)]

            val finalDisplayName = when {
                existingMatch == null -> info.displayName
                conflictPolicy == FileConflictPolicy.SKIP -> return null
                conflictPolicy == FileConflictPolicy.REPLACE -> {
                    runCatching { resolver.delete(existingMatch, null, null) }
                    info.displayName
                }
                else -> resolveUniqueFileName(info.displayName, existingItems.keys)
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
                put(MediaStore.MediaColumns.MIME_TYPE, info.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPathWithSlash)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (!useDownloadsCollection) {
                    info.title?.takeIf { it.isNotBlank() }?.let { put(MediaStore.Audio.Media.TITLE, it) }
                    info.artist?.takeIf { it.isNotBlank() }?.let { put(MediaStore.Audio.Media.ARTIST, it) }
                    info.album?.takeIf { it.isNotBlank() }?.let { put(MediaStore.Audio.Media.ALBUM, it) }
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                }
            }

            val destUri = resolver.insert(collection, values)
                ?: error("Could not create destination entry in $targetFolder")

            try {
                val copied = streamCopy(context, sourceUri, destUri, info.sizeBytes, onProgress)
                if (copied <= 0L) error("Copied audio file is empty")
                resolver.update(
                    destUri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                )
                return destUri
            } catch (e: Exception) {
                runCatching { resolver.delete(destUri, null, null) }
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val rootDir = Environment.getExternalStorageDirectory()
            val targetDir = File(rootDir, targetFolder).apply { mkdirs() }
            val existingNames = targetDir.list()?.toSet().orEmpty()
            val targetName = when {
                info.displayName.lowercase(Locale.ROOT) !in existingNames.map { it.lowercase(Locale.ROOT) } -> info.displayName
                conflictPolicy == FileConflictPolicy.SKIP -> return null
                conflictPolicy == FileConflictPolicy.REPLACE -> info.displayName
                else -> resolveUniqueFileName(info.displayName, existingNames)
            }
            val destFile = File(targetDir, targetName)
            val copied = resolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { out ->
                    copyStreamsWithProgress(input, out, info.sizeBytes, onProgress)
                }
            } ?: error("Cannot open source audio stream")
            if (copied <= 0L) {
                destFile.delete()
                error("Copied audio file is empty")
            }
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(info.mimeType), null)
            return Uri.fromFile(destFile)
        }
    }

    private fun performCopyToSafTree(
        context: Context,
        sourceUri: Uri,
        info: LocalAudioFileInfo,
        treeUri: Uri,
        conflictPolicy: FileConflictPolicy,
        onProgress: (Float) -> Unit,
    ): Uri? {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)

        val existingMap = linkedMapOf<String, Uri>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        runCatching {
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idCol < 0 || nameCol < 0) break
                    val childId = cursor.getString(idCol) ?: continue
                    val childName = cursor.getString(nameCol) ?: continue
                    existingMap[childName.lowercase(Locale.ROOT)] =
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                }
            }
        }

        val existingMatch = existingMap[info.displayName.lowercase(Locale.ROOT)]
        val finalName = when {
            existingMatch == null -> info.displayName
            conflictPolicy == FileConflictPolicy.SKIP -> return null
            conflictPolicy == FileConflictPolicy.REPLACE -> {
                runCatching { DocumentsContract.deleteDocument(resolver, existingMatch) }
                info.displayName
            }
            else -> resolveUniqueFileName(info.displayName, existingMap.keys)
        }

        val destDocUri = DocumentsContract.createDocument(resolver, parentDocUri, info.mimeType, finalName)
            ?: error("Could not create file in selected folder")

        try {
            val copied = streamCopy(context, sourceUri, destDocUri, info.sizeBytes, onProgress)
            if (copied <= 0L) error("Copied audio file is empty")
            return destDocUri
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, destDocUri) }
            throw e
        }
    }

    private fun queryExistingNamesInRelativePath(
        context: Context,
        collection: Uri,
        relativePathWithSlash: String,
    ): Map<String, Uri> {
        val result = linkedMapOf<String, Uri>()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return result
        runCatching {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf(relativePathWithSlash),
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idCol < 0 || nameCol < 0) break
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    result[name.lowercase(Locale.ROOT)] = ContentUris.withAppendedId(collection, id)
                }
            }
        }
        return result
    }

    private fun streamCopy(
        context: Context,
        sourceUri: Uri,
        destUri: Uri,
        expectedBytes: Long,
        onProgress: (Float) -> Unit,
    ): Long {
        val resolver = context.contentResolver
        return resolver.openInputStream(sourceUri)?.use { input ->
            resolver.openOutputStream(destUri)?.use { out ->
                copyStreamsWithProgress(input, out, expectedBytes, onProgress)
            } ?: error("Cannot open destination output stream")
        } ?: error("Cannot open source audio input stream")
    }

    private fun copyStreamsWithProgress(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        expectedBytes: Long,
        onProgress: (Float) -> Unit,
    ): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            total += read
            if (expectedBytes > 0L) {
                onProgress((total.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 1f))
            }
        }
        output.flush()
        onProgress(1f)
        return total
    }

    private fun tryDeleteStorageUri(context: Context, uri: Uri): Pair<Boolean, IntentSender?> {
        if (uri.scheme == "file") {
            val file = File(uri.path ?: return false to null)
            val deleted = !file.exists() || file.delete()
            if (deleted) {
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
            }
            return deleted to null
        }

        return try {
            val rows = context.contentResolver.delete(uri, null, null)
            if (rows > 0) {
                true to null
            } else {
                val docDeleted = runCatching {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                }.getOrDefault(false)
                if (docDeleted) {
                    true to null
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pending = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).intentSender
                    }.getOrNull()
                    false to pending
                } else {
                    false to null
                }
            }
        } catch (se: SecurityException) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val pending = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, listOf(uri)).intentSender
                    }.getOrNull()
                    false to pending
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && se is RecoverableSecurityException -> {
                    false to se.userAction.actionIntent.intentSender
                }
                else -> false to null
            }
        } catch (e: Exception) {
            Timber.tag("LocalMusicFileManager").w(e, "Failed to delete %s", uri)
            false to null
        }
    }

    private fun readableTreeFolderLabel(treeUri: Uri): String {
        val raw = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: treeUri.lastPathSegment.orEmpty()
        return raw.substringAfter(':', raw).trim('/').ifBlank { "Selected Folder" }
    }

    private fun android.database.Cursor.getStringOrNull(columnName: String): String? {
        val idx = getColumnIndex(columnName)
        return if (idx >= 0 && !isNull(idx)) getString(idx) else null
    }

    private fun android.database.Cursor.getLongOrDefault(columnName: String, fallback: Long): Long {
        val idx = getColumnIndex(columnName)
        return if (idx >= 0 && !isNull(idx)) getLong(idx) else fallback
    }
}
