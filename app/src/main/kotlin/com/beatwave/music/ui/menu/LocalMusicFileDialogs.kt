/**
 * Matrix Wave Player — Apple-Grade Glass Local Music File Manager Dialogs (Copy, Move & Delete) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.menu

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.beatwave.music.LocalDatabase
import com.beatwave.music.LocalPlayerConnection
import com.beatwave.music.utils.DestinationFolderOption
import com.beatwave.music.utils.FileConflictPolicy
import com.beatwave.music.utils.LocalAudioFileInfo
import com.beatwave.music.utils.LocalFileOpResult
import com.beatwave.music.utils.LocalFileOperation
import com.beatwave.music.utils.LocalMusicFileManager
import kotlinx.coroutines.launch

private val CrystalCyan = Color(0xFF38BDF8)
private val CrystalIndigo = Color(0xFF818CF8)
private val CrystalRose = Color(0xFFF43F5E)

@Composable
private fun Modifier.appleGlassPanel(
    isDark: Boolean,
    cornerRadius: Int = 28,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1A1D28).copy(alpha = 0.94f),
                Color(0xFF11131B).copy(alpha = 0.97f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFDFEFF).copy(alpha = 0.96f),
                Color(0xFFF1F4FA).copy(alpha = 0.98f),
            ),
        )
    }
    val rimBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.26f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.90f),
                Color.Black.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.70f),
            ),
        )
    }
    return this
        .clip(shape)
        .background(bgBrush)
        .border(width = 1.dp, brush = rimBrush, shape = shape)
}

/**
 * Advanced Apple-Grade Glass Folder Picker Dialog for Copying or Moving a local audio file
 * from its existing folder to another existing folder, newly created subfolder, or any
 * Storage Access Framework (SAF) folder on internal storage / SD card.
 */
@Composable
fun LocalMusicFolderTransferDialog(
    songId: String,
    songTitle: String,
    songArtist: String,
    operation: LocalFileOperation,
    onCompleted: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    require(operation == LocalFileOperation.COPY || operation == LocalFileOperation.MOVE)
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val primaryText = if (isDark) Color.White else Color(0xFF11131A)
    val secondaryText = if (isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF525A6B)
    val accentColor = if (operation == LocalFileOperation.MOVE) CrystalIndigo else CrystalCyan

    var fileInfo by remember { mutableStateOf<LocalAudioFileInfo?>(null) }
    var folders by remember { mutableStateOf<List<DestinationFolderOption>>(emptyList()) }
    var isLoadingFolders by remember { mutableStateOf(true) }
    var selectedPath by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateFolder by remember { mutableStateOf(false) }
    var newFolderInput by remember { mutableStateOf("") }
    var conflictPolicy by remember { mutableStateOf(FileConflictPolicy.KEEP_BOTH_RENAME) }
    var isRunning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var pendingMoveConfirmation by remember {
        mutableStateOf<LocalFileOpResult.NeedsSystemConfirmation?>(null)
    }

    LaunchedEffect(songId) {
        isLoadingFolders = true
        val info = LocalMusicFileManager.inspectLocalAudioFile(context, songId)
        fileInfo = info
        folders = LocalMusicFileManager.loadDestinationFolders(
            context = context,
            currentFolderPath = info?.folderPath.orEmpty(),
        )
        isLoadingFolders = false
    }

    fun stopIfCurrentlyPlayingDeleted(targetSongId: String) {
        val currentId = playerConnection?.mediaMetadata?.value?.id
        if (currentId == targetSongId) {
            runCatching {
                val player = playerConnection.player
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                } else {
                    player.stop()
                }
            }
        }
    }

    // Native Android 10/11+ delete confirmation launcher (used for Move's original-file cleanup)
    val systemDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val pending = pendingMoveConfirmation
        pendingMoveConfirmation = null
        if (pending != null) {
            scope.launch {
                if (result.resultCode == Activity.RESULT_OK) {
                    stopIfCurrentlyPlayingDeleted(pending.sourceSongId)
                    LocalMusicFileManager.finalizeMovedSongInDb(
                        context = context,
                        database = database,
                        oldSongId = pending.sourceSongId,
                        newSongUri = pending.copiedTargetUri,
                    )
                    val msg = "Moved to ${pending.targetPath}"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    isRunning = false
                    onCompleted(msg)
                } else {
                    // Copy succeeded, user declined deleting source
                    val msg = "Saved copy in ${pending.targetPath} (original kept)"
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    isRunning = false
                    onCompleted(msg)
                }
            }
        } else {
            isRunning = false
        }
    }

    // System Storage Picker (SAF OpenDocumentTree) for arbitrary folders / SD card
    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isRunning = true
            progress = 0.05f
            val res = if (operation == LocalFileOperation.COPY) {
                LocalMusicFileManager.copyLocalAudioToTreeUri(
                    context = context,
                    database = database,
                    sourceUriStr = songId,
                    treeUri = treeUri,
                    conflictPolicy = conflictPolicy,
                    onProgress = { progress = it },
                )
            } else {
                LocalMusicFileManager.moveLocalAudioToTreeUri(
                    context = context,
                    database = database,
                    sourceUriStr = songId,
                    treeUri = treeUri,
                    conflictPolicy = conflictPolicy,
                    onProgress = { progress = it },
                )
            }
            when (res) {
                is LocalFileOpResult.Success -> {
                    if (operation == LocalFileOperation.MOVE) {
                        stopIfCurrentlyPlayingDeleted(songId)
                    }
                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                    isRunning = false
                    onCompleted(res.message)
                }
                is LocalFileOpResult.NeedsSystemConfirmation -> {
                    pendingMoveConfirmation = res
                    systemDeleteLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
                }
                is LocalFileOpResult.Failure -> {
                    Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                    isRunning = false
                }
            }
        }
    }

    val filteredFolders = remember(folders, searchQuery) {
        if (searchQuery.isBlank()) folders
        else folders.filter {
            it.relativePath.contains(searchQuery.trim(), ignoreCase = true) ||
                it.displayName.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .appleGlassPanel(isDark = isDark, cornerRadius = 28)
                .padding(20.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (operation == LocalFileOperation.MOVE) {
                                Icons.Rounded.DriveFileMove
                            } else {
                                Icons.Rounded.ContentCopy
                            },
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = if (operation == LocalFileOperation.MOVE) "Move Music File" else "Copy Music File",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                        )
                        Text(
                            text = songTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isRunning) onDismiss() },
                    enabled = !isRunning,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = secondaryText,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Source file info pill
            val currentFolder = fileInfo?.folderPath ?: "Scanning…"
            val sizeLabel = fileInfo?.let { LocalMusicFileManager.formatFileSize(it.sizeBytes) } ?: ""
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.04f))
                    .border(
                        0.7.dp,
                        if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                        RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FROM FOLDER",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = accentColor,
                    )
                    Text(
                        text = currentFolder,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (sizeLabel.isNotBlank()) {
                    Text(
                        text = sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Quick utility row: + New Folder & Browse Device Folder (SAF)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (showCreateFolder) accentColor.copy(alpha = 0.22f) else if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                        .border(
                            0.75.dp,
                            if (showCreateFolder) accentColor.copy(alpha = 0.6f) else if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp),
                        )
                        .clickable(enabled = !isRunning) { showCreateFolder = !showCreateFolder }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "New Folder",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            maxLines = 1,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                        .border(
                            0.75.dp,
                            if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp),
                        )
                        .clickable(enabled = !isRunning) { safFolderLauncher.launch(null) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Browse Storage",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Inline New Folder creator
            AnimatedVisibility(visible = showCreateFolder) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newFolderInput,
                            onValueChange = { newFolderInput = it },
                            singleLine = true,
                            placeholder = { Text("e.g. Favorites or Music/Chill", fontSize = 13.sp) },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f),
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = 0.24f))
                                .border(0.8.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .clickable(enabled = newFolderInput.isNotBlank()) {
                                    val normalized = LocalMusicFileManager.normalizeRelativeAudioFolder(newFolderInput)
                                    val exists = folders.any { it.relativePath.equals(normalized, ignoreCase = true) }
                                    if (!exists) {
                                        folders = listOf(
                                            DestinationFolderOption(
                                                relativePath = normalized,
                                                displayName = normalized.substringAfterLast('/'),
                                                songCount = 0,
                                                isCurrentFolder = LocalMusicFileManager.isSameFolder(currentFolder, normalized),
                                                isPreset = false,
                                            ),
                                        ) + folders
                                    }
                                    selectedPath = normalized
                                    newFolderInput = ""
                                    showCreateFolder = false
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                            )
                        }
                    }
                    if (newFolderInput.isNotBlank()) {
                        Text(
                            text = "Destination: ${LocalMusicFileManager.normalizeRelativeAudioFolder(newFolderInput)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Search existing folders
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text("Filter folders…", fontSize = 13.sp, color = secondaryText) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(18.dp),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f),
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))

            // Conflict resolution row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "If exists:",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                )
                listOf(
                    FileConflictPolicy.KEEP_BOTH_RENAME to "Rename",
                    FileConflictPolicy.REPLACE to "Replace",
                    FileConflictPolicy.SKIP to "Skip",
                ).forEach { (policy, label) ->
                    val active = conflictPolicy == policy
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) accentColor.copy(alpha = 0.24f)
                                else if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f),
                            )
                            .border(
                                0.7.dp,
                                if (active) accentColor.copy(alpha = 0.65f)
                                else if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                                RoundedCornerShape(10.dp),
                            )
                            .clickable(enabled = !isRunning) { conflictPolicy = policy }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) accentColor else secondaryText,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Destination folders list
            if (isLoadingFolders) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filteredFolders, key = { it.relativePath }) { folder ->
                        val isBlocked = operation == LocalFileOperation.MOVE && folder.isCurrentFolder
                        val isSelected = selectedPath?.equals(folder.relativePath, ignoreCase = true) == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isSelected -> accentColor.copy(alpha = 0.22f)
                                        isDark -> Color.White.copy(alpha = 0.06f)
                                        else -> Color.Black.copy(alpha = 0.035f)
                                    },
                                )
                                .border(
                                    width = if (isSelected) 1.dp else 0.7.dp,
                                    color = when {
                                        isSelected -> accentColor.copy(alpha = 0.72f)
                                        isDark -> Color.White.copy(alpha = 0.12f)
                                        else -> Color.Black.copy(alpha = 0.07f)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable(enabled = !isRunning && !isBlocked) {
                                    selectedPath = folder.relativePath
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = if (isSelected) accentColor else if (isBlocked) secondaryText.copy(alpha = 0.4f) else secondaryText,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isBlocked) secondaryText.copy(alpha = 0.5f) else primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = folder.relativePath,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryText.copy(alpha = if (isBlocked) 0.5f else 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (folder.isCurrentFolder) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(secondaryText.copy(alpha = 0.16f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "Current",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = secondaryText,
                                    )
                                }
                            } else if (folder.songCount > 0) {
                                Text(
                                    text = "${folder.songCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryText,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (isRunning) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0.05f, 1f) },
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }

            Spacer(Modifier.height(14.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isRunning,
                ) {
                    Text("Cancel", color = secondaryText)
                }
                Spacer(Modifier.width(8.dp))
                val canExecute = !isRunning && !selectedPath.isNullOrBlank()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (canExecute) accentColor else accentColor.copy(alpha = 0.25f),
                        )
                        .clickable(enabled = canExecute) {
                            val destination = selectedPath ?: return@clickable
                            scope.launch {
                                isRunning = true
                                progress = 0.05f
                                val res = if (operation == LocalFileOperation.COPY) {
                                    LocalMusicFileManager.copyLocalAudioToFolder(
                                        context = context,
                                        database = database,
                                        sourceUriStr = songId,
                                        targetRelativeFolderRaw = destination,
                                        conflictPolicy = conflictPolicy,
                                        onProgress = { progress = it },
                                    )
                                } else {
                                    LocalMusicFileManager.moveLocalAudioToFolder(
                                        context = context,
                                        database = database,
                                        sourceUriStr = songId,
                                        targetRelativeFolderRaw = destination,
                                        conflictPolicy = conflictPolicy,
                                        onProgress = { progress = it },
                                    )
                                }
                                when (res) {
                                    is LocalFileOpResult.Success -> {
                                        if (operation == LocalFileOperation.MOVE) {
                                            stopIfCurrentlyPlayingDeleted(songId)
                                        }
                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                        isRunning = false
                                        onCompleted(res.message)
                                    }
                                    is LocalFileOpResult.NeedsSystemConfirmation -> {
                                        pendingMoveConfirmation = res
                                        systemDeleteLauncher.launch(
                                            IntentSenderRequest.Builder(res.intentSender).build(),
                                        )
                                    }
                                    is LocalFileOpResult.Failure -> {
                                        Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                                        isRunning = false
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = if (isRunning) {
                            if (operation == LocalFileOperation.MOVE) "Moving…" else "Copying…"
                        } else {
                            if (operation == LocalFileOperation.MOVE) "Move Here" else "Copy Here"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (canExecute) Color(0xFF061018) else primaryText.copy(alpha = 0.45f),
                    )
                }
            }
        }
    }
}

/**
 * Apple-Grade Glass Delete Confirmation Dialog for local storage audio files.
 * Supports permanent device storage deletion (with Android 10/11+ native system confirmation)
 * as well as library-only removal.
 */
@Composable
fun LocalMusicDeleteConfirmDialog(
    songId: String,
    songTitle: String,
    songArtist: String,
    onCompleted: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val primaryText = if (isDark) Color.White else Color(0xFF11131A)
    val secondaryText = if (isDark) Color.White.copy(alpha = 0.70f) else Color(0xFF525A6B)

    var fileInfo by remember { mutableStateOf<LocalAudioFileInfo?>(null) }
    var isDeleting by remember { mutableStateOf(false) }

    LaunchedEffect(songId) {
        fileInfo = LocalMusicFileManager.inspectLocalAudioFile(context, songId)
    }

    fun stopIfCurrentlyPlaying() {
        val currentId = playerConnection?.mediaMetadata?.value?.id
        if (currentId == songId) {
            runCatching {
                val player = playerConnection.player
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                } else {
                    player.stop()
                }
            }
        }
    }

    val systemDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        scope.launch {
            if (result.resultCode == Activity.RESULT_OK) {
                stopIfCurrentlyPlaying()
                LocalMusicFileManager.finalizeDeletedSongInDb(context, database, songId)
                val msg = "Deleted \"$songTitle\" from device"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                isDeleting = false
                onCompleted(msg)
            } else {
                isDeleting = false
                Toast.makeText(context, "Delete cancelled", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .appleGlassPanel(isDark = isDark, cornerRadius = 28)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CrystalRose.copy(alpha = 0.18f))
                        .border(0.9.dp, CrystalRose.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        tint = CrystalRose,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Delete Local Music",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                    )
                    Text(
                        text = songTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            val folderText = fileInfo?.folderPath ?: "Device Storage"
            val sizeText = fileInfo?.let { LocalMusicFileManager.formatFileSize(it.sizeBytes) }.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                    .border(
                        0.7.dp,
                        if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f),
                        RoundedCornerShape(16.dp),
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Artist: ${songArtist.ifBlank { "Unknown Artist" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Folder: $folderText" + if (sizeText.isNotBlank()) " • $sizeText" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(16.dp))

            // Primary destructive action: Delete physical file from device storage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CrystalRose.copy(alpha = if (isDeleting) 0.45f else 0.90f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .clickable(enabled = !isDeleting) {
                        scope.launch {
                            isDeleting = true
                            when (val res = LocalMusicFileManager.deleteLocalAudio(context, database, songId)) {
                                is LocalFileOpResult.Success -> {
                                    stopIfCurrentlyPlaying()
                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                    isDeleting = false
                                    onCompleted(res.message)
                                }
                                is LocalFileOpResult.NeedsSystemConfirmation -> {
                                    systemDeleteLauncher.launch(
                                        IntentSenderRequest.Builder(res.intentSender).build(),
                                    )
                                }
                                is LocalFileOpResult.Failure -> {
                                    Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                                    isDeleting = false
                                }
                            }
                        }
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isDeleting) "Deleting…" else "Delete from Device Storage",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }

            Spacer(Modifier.height(8.dp))

            // Secondary safe option: Remove from library index only
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                    .border(
                        0.75.dp,
                        if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.09f),
                        RoundedCornerShape(16.dp),
                    )
                    .clickable(enabled = !isDeleting) {
                        scope.launch {
                            isDeleting = true
                            LocalMusicFileManager.removeFromLibraryOnly(context, database, songId)
                            val msg = "Removed from Matrix Wave library"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            isDeleting = false
                            onCompleted(msg)
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Remove from Library Only",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryText,
                )
            }

            Spacer(Modifier.height(6.dp))

            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Cancel", color = secondaryText)
            }
        }
    }
}
