/**
 * Matrix Wave — Thin Neon Wave Video Seekbar & Live Frame Scrubber Preview (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.ui.component.formatVideoDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Lightweight, cancellable, bucket-cached video frame extractor for live seekbar preview.
 * Supports local `content://` and `file://` URIs and safely falls back for network streams.
 */
private class VideoScrubFrameExtractor(
    private val context: Context,
    private val videoUri: String,
) {
    private val cache = LruCache<Long, Bitmap>(24)
    private val lock = Any()
    private var retriever: MediaMetadataRetriever? = null
    private var failedToOpen = false

    private fun ensureRetriever(): MediaMetadataRetriever? {
        if (failedToOpen || videoUri.isBlank()) return null
        retriever?.let { return it }
        return runCatching {
            val r = MediaMetadataRetriever()
            val lower = videoUri.lowercase()
            if (lower.startsWith("http://") || lower.startsWith("https://")) {
                r.setDataSource(videoUri, mapOf("User-Agent" to "MatrixWave/1.1.0"))
            } else {
                r.setDataSource(context, Uri.parse(videoUri))
            }
            retriever = r
            r
        }.onFailure {
            failedToOpen = true
        }.getOrNull()
    }

    fun getCached(positionMs: Long): Bitmap? {
        val bucketMs = (positionMs / 500L) * 500L
        return cache.get(bucketMs)
    }

    suspend fun extractFrame(positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val bucketMs = (positionMs.coerceAtLeast(0L) / 500L) * 500L
        cache.get(bucketMs)?.let { return@withContext it }

        synchronized(lock) {
            cache.get(bucketMs)?.let { return@withContext it }
            val r = ensureRetriever() ?: return@withContext null
            val timeUs = bucketMs * 1000L
            val bmp = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    r.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        320,
                        180,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            }.getOrNull()
            if (bmp != null) {
                cache.put(bucketMs, bmp)
            }
            bmp
        }
    }

    fun release() {
        synchronized(lock) {
            runCatching { retriever?.release() }
            retriever = null
            cache.evictAll()
        }
    }
}

/**
 * Thin, clean Neon Wave video seekbar with floating live video frame & timestamp preview
 * whenever the user drags across the timeline.
 */
@Composable
fun NeonWaveVideoSeekbar(
    videoUri: String,
    positionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    isPlaying: Boolean,
    neonPrimary: Color,
    neonSecondary: Color,
    timestampColor: Color,
    onScrubStart: () -> Unit,
    onScrubPositionChange: (Long) -> Unit,
    onScrubFinish: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val safeDur = durationMs.coerceAtLeast(1L)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragStartPositionMs by remember { mutableLongStateOf(0L) }
    var trackWidthPx by remember { mutableIntStateOf(1) }

    val displayFraction = if (isDragging) {
        dragFraction.coerceIn(0f, 1f)
    } else {
        (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    }
    val bufferedFraction = (bufferedPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val displayPosMs = if (isDragging) (displayFraction * safeDur).toLong() else positionMs

    // Frame extractor bound to current video URI
    val extractor = remember(context, videoUri) {
        VideoScrubFrameExtractor(context, videoUri)
    }
    DisposableEffect(extractor) {
        onDispose { extractor.release() }
    }

    var previewBitmap by remember(videoUri) { mutableStateOf<Bitmap?>(null) }

    // Debounced frame lookup while scrubbing
    LaunchedEffect(isDragging, displayPosMs, videoUri) {
        if (!isDragging || durationMs <= 0L) return@LaunchedEffect
        val cached = extractor.getCached(displayPosMs)
        if (cached != null) {
            previewBitmap = cached
            return@LaunchedEffect
        }
        delay(55L)
        val bmp = extractor.extractFrame(displayPosMs)
        if (bmp != null) {
            previewBitmap = bmp
        }
    }

    // Smooth soft wave glide while playing
    val infiniteTransition = rememberInfiniteTransition(label = "neonSeekbarWave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "seekbarWavePhase",
    )
    val effectivePhase = if (isPlaying || isDragging) wavePhase else 0f

    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 6.5.dp else 4.5.dp,
        animationSpec = tween(140),
        label = "seekbarThumbRadius",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Floating Video Screen Preview Bubble above thumb while scrubbing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isDragging) 104.dp else 0.dp),
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging && durationMs > 0L,
                enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.90f, animationSpec = tween(120)),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f, animationSpec = tween(120)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset {
                        val cardWidthPx = with(density) { 156.dp.roundToPx() }
                        val thumbX = (displayFraction * trackWidthPx).roundToInt()
                        // Offset by the elapsed timestamp width (~44dp) so card centers accurately over the thumb
                        val leftTimePadPx = with(density) { 46.dp.roundToPx() }
                        val totalAvailPx = trackWidthPx + leftTimePadPx * 2
                        val desiredX = leftTimePadPx + thumbX - cardWidthPx / 2
                        val clampedX = desiredX.coerceIn(0, (totalAvailPx - cardWidthPx).coerceAtLeast(0))
                        IntOffset(x = clampedX, y = 0)
                    },
            ) {
                VideoScrubPreviewBubble(
                    bitmap = previewBitmap,
                    targetPositionMs = displayPosMs,
                    durationMs = durationMs,
                    deltaMs = displayPosMs - dragStartPositionMs,
                    neonPrimary = neonPrimary,
                    neonSecondary = neonSecondary,
                )
            }
        }

        // Main Thin Neon Wave Seekbar Row: 00:18 ~~~●──────── 04:32
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = formatVideoDuration(displayPosMs),
                color = timestampColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(safeDur) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val targetMs = (frac * safeDur).toLong()
                            dragStartPositionMs = positionMs
                            onScrubStart()
                            onScrubPositionChange(targetMs)
                            onScrubFinish(targetMs)
                        }
                    }
                    .pointerInput(safeDur) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                dragStartPositionMs = positionMs
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                dragFraction = frac
                                onScrubStart()
                                onScrubPositionChange((frac * safeDur).toLong())
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                dragFraction = frac
                                onScrubPositionChange((frac * safeDur).toLong())
                            },
                            onDragEnd = {
                                val targetMs = (dragFraction.coerceIn(0f, 1f) * safeDur).toLong()
                                isDragging = false
                                onScrubFinish(targetMs)
                            },
                            onDragCancel = {
                                val targetMs = (dragFraction.coerceIn(0f, 1f) * safeDur).toLong()
                                isDragging = false
                                onScrubFinish(targetMs)
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                ) {
                    val w = size.width
                    val cy = size.height / 2f
                    val trackStroke = 2.2.dp.toPx()
                    val thumbX = (displayFraction * w).coerceIn(0f, w)
                    val bufX = (bufferedFraction * w).coerceIn(0f, w)

                    // 1. Thin translucent inactive track
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f),
                        start = Offset(0f, cy),
                        end = Offset(w, cy),
                        strokeWidth = trackStroke,
                        cap = StrokeCap.Round,
                    )

                    // 2. Thin buffered progress track
                    if (bufX > thumbX) {
                        drawLine(
                            color = neonSecondary.copy(alpha = 0.30f),
                            start = Offset(thumbX, cy),
                            end = Offset(bufX, cy),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round,
                        )
                    }

                    // 3. Thin Clean Neon Wave active played track
                    if (thumbX > 2f) {
                        val wavePath = Path()
                        val wavelengthPx = 22.dp.toPx()
                        val ampPx = if (isDragging) 2.7.dp.toPx() else 2.1.dp.toPx()
                        val stepPx = 2.5f
                        var x = 0f
                        var started = false
                        while (x <= thumbX) {
                            // Smooth taper near start & thumb so wave joins cleanly into the thumb
                            val edgeStart = (x / 14f).coerceIn(0f, 1f)
                            val edgeEnd = ((thumbX - x) / 14f).coerceIn(0f, 1f)
                            val env = minOf(edgeStart, edgeEnd)
                            val angle = (x / wavelengthPx) * 2f * PI.toFloat() - effectivePhase
                            val y = cy + sin(angle) * ampPx * env
                            if (!started) {
                                wavePath.moveTo(x, y)
                                started = true
                            } else {
                                wavePath.lineTo(x, y)
                            }
                            x += stepPx
                        }
                        wavePath.lineTo(thumbX, cy)

                        val neonBrush = Brush.horizontalGradient(
                            colors = listOf(neonPrimary, neonSecondary, Color.White.copy(alpha = 0.92f)),
                            startX = 0f,
                            endX = thumbX.coerceAtLeast(1f),
                        )

                        // Soft outer neon glow
                        drawPath(
                            path = wavePath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    neonPrimary.copy(alpha = 0.42f),
                                    neonSecondary.copy(alpha = 0.48f),
                                ),
                                startX = 0f,
                                endX = thumbX.coerceAtLeast(1f),
                            ),
                            style = Stroke(
                                width = 6.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        // Crisp thin neon core line
                        drawPath(
                            path = wavePath,
                            brush = neonBrush,
                            style = Stroke(
                                width = 2.3.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }

                    // 4. Compact Glowing Neon Thumb
                    val rPx = thumbRadius.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                neonSecondary.copy(alpha = if (isDragging) 0.72f else 0.48f),
                                Color.Transparent,
                            ),
                            center = Offset(thumbX, cy),
                            radius = rPx * 2.5f,
                        ),
                        radius = rPx * 2.5f,
                        center = Offset(thumbX, cy),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = rPx,
                        center = Offset(thumbX, cy),
                    )
                    drawCircle(
                        color = neonSecondary,
                        radius = rPx,
                        center = Offset(thumbX, cy),
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }
            }

            Text(
                text = formatVideoDuration(durationMs),
                color = timestampColor.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun VideoScrubPreviewBubble(
    bitmap: Bitmap?,
    targetPositionMs: Long,
    durationMs: Long,
    deltaMs: Long,
    neonPrimary: Color,
    neonSecondary: Color,
) {
    val deltaSec = deltaMs / 1000L
    val deltaLabel = when {
        abs(deltaSec) < 1L -> null
        deltaSec > 0L -> "+${formatVideoDuration(deltaMs)}"
        else -> "-${formatVideoDuration(abs(deltaMs))}"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE60B1020),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                listOf(neonPrimary.copy(alpha = 0.85f), neonSecondary.copy(alpha = 0.85f)),
            ),
        ),
        shadowElevation = 12.dp,
        modifier = Modifier
            .width(156.dp)
            .height(98.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Preview frame",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    neonPrimary.copy(alpha = 0.25f),
                                    Color(0xFF0A0F1E),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = neonSecondary.copy(alpha = 0.85f),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            // Bottom gradient scrim + timestamp & delta badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${formatVideoDuration(targetPositionMs)} / ${formatVideoDuration(durationMs)}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (deltaLabel != null) {
                        Text(
                            text = deltaLabel,
                            color = neonSecondary,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
