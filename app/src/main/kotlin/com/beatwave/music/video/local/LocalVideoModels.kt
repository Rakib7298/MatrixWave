/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.local

import androidx.compose.runtime.Immutable

enum class LocalVideoSortMode(val label: String) {
    DATE("Recently Added"),
    NAME("Name"),
    RECENTLY_PLAYED("Recently Played"),
    DURATION("Duration"),
    SIZE("File Size"),
    RESOLUTION("Resolution"),
    ;

    companion object {
        fun fromNameOrDefault(raw: String?): LocalVideoSortMode =
            entries.firstOrNull { it.name == raw } ?: DATE
    }
}

@Immutable
data class LocalVideoItem(
    val uri: String,
    val mediaStoreId: Long,
    val title: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val folderPath: String,
    val folderName: String,
) {
    val resolutionLabel: String
        get() = when {
            width <= 0 || height <= 0 -> ""
            maxOf(width, height) >= 3840 -> "4K"
            maxOf(width, height) >= 2560 -> "2K"
            maxOf(width, height) >= 1920 -> "1080p"
            maxOf(width, height) >= 1280 -> "720p"
            maxOf(width, height) >= 854 -> "480p"
            else -> "${minOf(width, height)}p"
        }

    val pixelCount: Long
        get() = width.toLong() * height.toLong()
}

@Immutable
data class LocalVideoFolder(
    val path: String,
    val name: String,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val previewUri: String?,
)

@Immutable
data class DuplicateVideoGroup(
    val signature: String,
    val videos: List<LocalVideoItem>,
)
