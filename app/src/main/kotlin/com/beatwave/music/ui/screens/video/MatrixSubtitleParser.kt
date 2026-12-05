/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import androidx.media3.common.MimeTypes

/**
 * Pure-Kotlin external subtitle parser supporting SRT, WebVTT, and ASS/SSA files.
 *
 * Rendering parsed external cues through an overlay enables real-time millisecond
 * sync delay (`-5000ms .. +5000ms`) and custom typography/styling across all devices,
 * while Media3 handles embedded container tracks natively.
 */
object MatrixSubtitleParser {

    const val MAX_SUBTITLE_BYTES: Int = 5 * 1024 * 1024

    data class Cue(
        val startMs: Long,
        val endMs: Long,
        val text: String,
    )

    enum class Format { SRT, VTT, ASS_SSA }

    fun detectFormat(fileName: String?, contentSample: String): Format {
        val lower = fileName?.lowercase().orEmpty()
        return when {
            lower.endsWith(".vtt") || contentSample.trimStart().startsWith("WEBVTT", ignoreCase = true) -> Format.VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") || contentSample.contains("[Events]", ignoreCase = true) -> Format.ASS_SSA
            else -> Format.SRT
        }
    }

    fun detectMimeType(fileName: String?): String {
        val lower = fileName?.lowercase().orEmpty()
        return when {
            lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    fun parse(rawContent: String, fileNameHint: String? = null): List<Cue> {
        require(rawContent.toByteArray(Charsets.UTF_8).size <= MAX_SUBTITLE_BYTES) {
            "Subtitle file exceeds 5 MB limit"
        }
        val clean = rawContent.removePrefix("\uFEFF")
        return when (detectFormat(fileNameHint, clean)) {
            Format.ASS_SSA -> parseAss(clean)
            Format.SRT, Format.VTT -> parseSrtOrVtt(clean)
        }.sortedBy { it.startMs }
    }

    /**
     * Finds the active cue text at [positionMs], shifted by [delayMs].
     * Positive [delayMs] delays subtitles (shows them later); negative shows them earlier.
     */
    fun activeTextAt(cues: List<Cue>, positionMs: Long, delayMs: Long = 0L): String? {
        if (cues.isEmpty()) return null
        val adjusted = positionMs - delayMs
        val matched = cues.filter { adjusted in it.startMs..it.endMs }
        if (matched.isEmpty()) return null
        return matched.joinToString("\n") { it.text }
    }

    private fun parseSrtOrVtt(content: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        val normalized = content.replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("\n{2,}"))

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val timingIdx = lines.indexOfFirst { it.contains("-->") }
            if (timingIdx < 0) continue

            val timingLine = lines[timingIdx]
            val parts = timingLine.split("-->")
            if (parts.size < 2) continue

            val startMs = parseTimestampMs(parts[0].trim()) ?: continue
            val endToken = parts[1].trim().substringBefore(' ')
            val endMs = parseTimestampMs(endToken) ?: continue
            if (endMs <= startMs) continue

            val textLines = lines.drop(timingIdx + 1)
            val text = stripMarkup(textLines.joinToString("\n")).trim()
            if (text.isNotEmpty()) {
                cues.add(Cue(startMs = startMs, endMs = endMs, text = text))
            }
        }
        return cues
    }

    private fun parseAss(content: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        var inEvents = false
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.equals("[Events]", ignoreCase = true)) {
                inEvents = true
                continue
            }
            if (line.startsWith("[") && line.endsWith("]") && !line.equals("[Events]", ignoreCase = true)) {
                inEvents = false
                continue
            }
            if (!inEvents) continue

            if (line.startsWith("Format:", ignoreCase = true)) {
                val cols = line.substringAfter(":").split(',').map { it.trim().lowercase() }
                cols.indexOf("start").takeIf { it >= 0 }?.let { startIdx = it }
                cols.indexOf("end").takeIf { it >= 0 }?.let { endIdx = it }
                cols.indexOf("text").takeIf { it >= 0 }?.let { textIdx = it }
                continue
            }

            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = line.substringAfter(":").trimStart()
            val fields = payload.split(',', limit = textIdx + 1)
            if (fields.size <= textIdx) continue

            val startMs = parseAssTimeMs(fields[startIdx].trim()) ?: continue
            val endMs = parseAssTimeMs(fields[endIdx].trim()) ?: continue
            if (endMs <= startMs) continue

            val cleanedText = fields[textIdx]
                .replace("\\N", "\n")
                .replace("\\n", "\n")
                .replace("\\h", " ")
                .replace(Regex("\\{[^}]*}"), "")
                .trim()
            if (cleanedText.isNotEmpty()) {
                cues.add(Cue(startMs = startMs, endMs = endMs, text = cleanedText))
            }
        }
        return cues
    }

    internal fun parseTimestampMs(raw: String): Long? {
        val clean = raw.trim().replace(',', '.')
        val parts = clean.split(':')
        return when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val secParts = parts[2].split('.')
                val s = secParts[0].toLongOrNull() ?: return null
                val ms = parseMillisFraction(secParts.getOrNull(1))
                ((h * 3600) + (m * 60) + s) * 1000L + ms
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val secParts = parts[1].split('.')
                val s = secParts[0].toLongOrNull() ?: return null
                val ms = parseMillisFraction(secParts.getOrNull(1))
                ((m * 60) + s) * 1000L + ms
            }
            else -> null
        }
    }

    private fun parseAssTimeMs(raw: String): Long? {
        // ASS format: H:MM:SS.cc (centiseconds)
        val parts = raw.trim().split(':')
        if (parts.size != 3) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val secParts = parts[2].split('.')
        val s = secParts[0].toLongOrNull() ?: return null
        val cs = secParts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0L
        return ((h * 3600) + (m * 60) + s) * 1000L + cs * 10L
    }

    private fun parseMillisFraction(frac: String?): Long {
        if (frac.isNullOrBlank()) return 0L
        val digits = frac.filter { it.isDigit() }
        if (digits.isEmpty()) return 0L
        return digits.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
    }

    private fun stripMarkup(text: String): String =
        text.replace(Regex("<[^>]+>"), "")
}
