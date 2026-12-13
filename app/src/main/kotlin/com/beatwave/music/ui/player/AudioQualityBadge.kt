package com.beatwave.music.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.beatwave.music.R
import com.beatwave.music.playback.PlayerConnection
import com.beatwave.music.utils.LocalAudioProperties
import com.beatwave.music.utils.readLocalAudioProperties
import java.util.Locale

@Composable
fun AudioQualityBadge(
    playerConnection: PlayerConnection,
    tint: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentFormat by playerConnection.currentFormat.collectAsState(initial = null)
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val activePlayer by playerConnection.service.playerFlow.collectAsState()

    var formatRefreshTick by remember { mutableIntStateOf(0) }
    DisposableEffect(activePlayer) {
        val player = activePlayer
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_TRACKS_CHANGED,
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_POSITION_DISCONTINUITY,
                    )
                ) {
                    formatRefreshTick++
                }
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }

    val playerFormat: Format? = remember(activePlayer, formatRefreshTick, mediaMetadata?.id) {
        (activePlayer as? ExoPlayer)?.audioFormat
    }

    var localProps by remember(mediaMetadata?.id) { mutableStateOf<LocalAudioProperties?>(null) }
    LaunchedEffect(mediaMetadata?.id) {
        val id = mediaMetadata?.id
        localProps = if (id != null && (id.startsWith("content://") || id.startsWith("file://"))) {
            readLocalAudioProperties(context, id)
        } else {
            null
        }
    }

    val animatedRotation = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "QualityIconTransition")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "QualityIconRotation",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val iconBrush = Brush.sweepGradient(
        colors = listOf(
            Color.Transparent,
            tint.copy(alpha = 1.0f),
            Color.Transparent,
        ),
    )

    val badgeText = remember(playerFormat, currentFormat, localProps) {
        formatRealTimeAudioMetadata(
            playerFormat = playerFormat,
            dbFormat = currentFormat,
            localProps = localProps,
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(R.drawable.stream_old_player),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier
                .size(12.dp)
                .graphicsLayer(alpha = 0.99f)
                .drawWithCache {
                    onDrawWithContent {
                        drawContent()
                        rotate(animatedRotation.value) {
                            drawRect(iconBrush, blendMode = BlendMode.SrcIn)
                        }
                    }
                },
        )
        Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
            color = tint.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun formatRealTimeAudioMetadata(
    playerFormat: Format?,
    dbFormat: com.beatwave.music.db.entities.FormatEntity?,
    localProps: LocalAudioProperties?,
): String {
    val mime = (playerFormat?.sampleMimeType ?: localProps?.mimeType ?: dbFormat?.mimeType)?.lowercase(Locale.US) ?: ""
    val codecs = (playerFormat?.codecs ?: dbFormat?.codecs)?.lowercase(Locale.US) ?: ""

    val codecLabel = when {
        mime.contains("flac") || codecs.contains("flac") -> "FLAC"
        mime.contains("alac") || codecs.contains("alac") -> "ALAC"
        mime.contains("opus") || codecs.contains("opus") -> "OPUS"
        mime.contains("mp4a") || mime.contains("aac") || codecs.contains("mp4a") || codecs.contains("aac") -> "AAC"
        mime.contains("mp3") || mime.contains("mpeg") || codecs.contains("mp3") || codecs.contains("mpeg") -> "MP3"
        mime.contains("wav") || mime.contains("raw") -> "WAV"
        mime.contains("vorbis") || codecs.contains("vorbis") -> "OGG"
        mime.contains("webm") || codecs.contains("webm") -> "WEBM"
        mime.isNotBlank() -> mime.substringAfter('/').uppercase(Locale.US)
        else -> null
    }

    val rawBitrateBps = listOfNotNull(
        playerFormat?.bitrate?.takeIf { it > 0 },
        playerFormat?.averageBitrate?.takeIf { it > 0 },
        playerFormat?.peakBitrate?.takeIf { it > 0 },
        localProps?.bitrateBps?.takeIf { it > 0 },
        dbFormat?.bitrate?.takeIf { it > 0 },
    ).firstOrNull()

    val sampleRateHz = listOfNotNull(
        playerFormat?.sampleRate?.takeIf { it > 0 },
        localProps?.sampleRateHz?.takeIf { it > 0 },
        dbFormat?.sampleRate?.takeIf { it > 0 },
    ).firstOrNull()

    val channelCount = listOfNotNull(
        playerFormat?.channelCount?.takeIf { it > 0 },
        localProps?.channelCount?.takeIf { it > 0 },
    ).firstOrNull()

    val bitDepth = localProps?.bitsPerSample?.takeIf { it > 0 } ?: when (playerFormat?.pcmEncoding) {
        C.ENCODING_PCM_8BIT -> 8
        C.ENCODING_PCM_16BIT -> 16
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
        else -> null
    }?.takeIf { codecLabel in setOf("FLAC", "ALAC", "WAV") || localProps?.isLossless == true }

    val channelLabel = when (channelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        null -> null
        else -> "${channelCount}ch"
    }

    val sampleRateLabel = sampleRateHz?.let { sr ->
        val khz = sr / 1000.0
        if (sr % 1000 == 0) "${sr / 1000} kHz" else String.format(Locale.US, "%.1f kHz", khz)
    }

    val leadMetric = when {
        bitDepth != null && (codecLabel in setOf("FLAC", "ALAC", "WAV") || rawBitrateBps == null) -> "$bitDepth-bit"
        rawBitrateBps != null -> "${rawBitrateBps / 1000} kbps"
        else -> null
    }

    val parts = listOfNotNull(leadMetric, codecLabel, sampleRateLabel, channelLabel)
    return if (parts.isNotEmpty()) parts.joinToString(" | ") else "—"
}
