/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video

import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.local.LocalVideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Unified playback item for both Local Videos and IPTV Channels.
 */
data class PlayableVideoEntry(
    val mediaKey: String,
    val title: String,
    val uri: String,
    val subtitle: String? = null,
    val logoUrl: String? = null,
    val isLiveIptv: Boolean = false,
    val channelId: String? = null,
    val durationMs: Long = 0L,
    val resumePositionMs: Long = 0L,
    val isPrivateVault: Boolean = false,
    val persistentNumber: Int? = null,
    val httpHeadersJson: String? = null,
    val vaultItemId: String? = null,
)

data class ActiveVideoSession(
    val queue: List<PlayableVideoEntry> = emptyList(),
    val currentIndex: Int = 0,
) {
    val current: PlayableVideoEntry?
        get() = queue.getOrNull(currentIndex)
}

/**
 * In-memory playback queue holder shared cleanly between VideoHome / IPTV Browser
 * and the full-screen unified Video & IPTV Player without serializing giant channel
 * lists through NavController route arguments.
 */
@Singleton
class VideoSessionHolder @Inject constructor() {
    private val _session = MutableStateFlow(ActiveVideoSession())
    val session: StateFlow<ActiveVideoSession> = _session.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private val _isVideoPlayerActive = MutableStateFlow(false)
    val isVideoPlayerActive: StateFlow<Boolean> = _isVideoPlayerActive.asStateFlow()

    private val _isVideoActivelyPlaying = MutableStateFlow(false)
    val isVideoActivelyPlaying: StateFlow<Boolean> = _isVideoActivelyPlaying.asStateFlow()

    private val _videoDimensions = MutableStateFlow(16 to 9)
    val videoDimensions: StateFlow<Pair<Int, Int>> = _videoDimensions.asStateFlow()

    fun setInPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun setVideoPlayerActive(active: Boolean) {
        _isVideoPlayerActive.value = active
        if (!active) _isVideoActivelyPlaying.value = false
    }

    fun setVideoActivelyPlaying(playing: Boolean) {
        _isVideoActivelyPlaying.value = playing
    }

    fun updateVideoDimensions(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            _videoDimensions.value = width to height
        }
    }

    fun openLocalVideos(
        videos: List<LocalVideoItem>,
        startIndex: Int,
        resumeMap: Map<String, Long> = emptyMap(),
    ) {
        val queue = videos.map { v ->
            PlayableVideoEntry(
                mediaKey = v.uri,
                title = v.title,
                uri = v.uri,
                subtitle = listOfNotNull(v.folderName, v.resolutionLabel.takeIf { it.isNotBlank() }).joinToString(" • "),
                isLiveIptv = false,
                durationMs = v.durationMs,
                resumePositionMs = resumeMap[v.uri] ?: 0L,
            )
        }
        _session.value = ActiveVideoSession(
            queue = queue,
            currentIndex = startIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
        )
    }

    fun openIptvChannels(
        channels: List<IptvChannelEntity>,
        startIndex: Int,
    ) {
        val queue = channels.map { ch ->
            PlayableVideoEntry(
                mediaKey = "iptv:${ch.id}",
                title = ch.name,
                uri = ch.streamUrl,
                subtitle = ch.groupTitle,
                logoUrl = ch.logoUrl,
                isLiveIptv = ch.isLiveStream,
                channelId = ch.id,
                persistentNumber = ch.persistentNumber.takeIf { it > 0 } ?: ch.channelNumber,
                httpHeadersJson = ch.httpHeadersJson,
            )
        }
        _session.value = ActiveVideoSession(
            queue = queue,
            currentIndex = startIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
        )
    }

    fun openSingleEntry(entry: PlayableVideoEntry) {
        _session.value = ActiveVideoSession(queue = listOf(entry), currentIndex = 0)
    }

    fun openEntries(entries: List<PlayableVideoEntry>, startIndex: Int) {
        if (entries.isEmpty()) return
        _session.value = ActiveVideoSession(
            queue = entries,
            currentIndex = startIndex.coerceIn(0, entries.lastIndex),
        )
    }

    fun selectIndex(index: Int) {
        val current = _session.value
        if (index in current.queue.indices) {
            _session.value = current.copy(currentIndex = index)
        }
    }
}
