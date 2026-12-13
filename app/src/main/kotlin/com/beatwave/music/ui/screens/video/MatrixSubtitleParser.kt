/**
 * Matrix Wave Player — Advanced Subtitle Parser & Serializer (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import androidx.media3.common.MimeTypes
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

/**
 * Pure-Kotlin subtitle parser & serializer supporting SRT, WebVTT, ASS/SSA, and TTML/DFXP
 * with automatic charset detection (UTF-8 / UTF-16 / Windows-1252 / ISO-8859-1).
 */
object MatrixSubtitleParser {

    const val MAX_SUBTITLE_BYTES: Int = 5 * 1024 * 1024

    data class Cue(
        val startMs: Long,
        val endMs: Long,
        val text: String,
    )

    enum class Format { SRT, VTT, ASS_SSA, TTML }

    fun decodeBytes(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, Charsets.UTF_16LE)
            }
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, Charsets.UTF_16BE)
            }
        }
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return runCatching {
            utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrElse {
            val win1252 = runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.ISO_8859_1)
            String(bytes, win1252)
        }
    }

    fun detectFormat(fileName: String?, contentSample: String): Format {
        val lower = fileName?.lowercase().orEmpty()
        val trimmed = contentSample.trimStart()
        return when {
            lower.endsWith(".vtt") || trimmed.startsWith("WEBVTT", ignoreCase = true) -> Format.VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") || contentSample.contains("[Events]", ignoreCase = true) -> Format.ASS_SSA
            lower.endsWith(".ttml") || lower.endsWith(".dfxp") ||
                trimmed.contains("<tt", ignoreCase = true) && trimmed.contains("<p", ignoreCase = true) -> Format.TTML
            else -> Format.SRT
        }
    }

    fun detectMimeType(fileName: String?): String {
        val lower = fileName?.lowercase().orEmpty()
        return when {
            lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            lower.endsWith(".ttml") || lower.endsWith(".dfxp") -> MimeTypes.APPLICATION_TTML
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
            Format.TTML -> parseTtml(clean)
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

    fun toSrtString(cues: List<Cue>): String = buildString {
        cues.forEachIndexed { idx, cue ->
            append(idx + 1).append('\n')
            append(formatSrtTime(cue.startMs)).append(" --> ").append(formatSrtTime(cue.endMs)).append('\n')
            append(cue.text.trim()).append("\n\n")
        }
    }

    fun toVttString(cues: List<Cue>): String = buildString {
        append("WEBVTT\n\n")
        cues.forEach { cue ->
            append(formatVttTime(cue.startMs)).append(" --> ").append(formatVttTime(cue.endMs)).append('\n')
            append(cue.text.trim()).append("\n\n")
        }
    }

    private fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val h = safe / 3_600_000L
        val m = (safe % 3_600_000L) / 60_000L
        val s = (safe % 60_000L) / 1_000L
        val milli = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, milli)
    }

    private fun formatVttTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val h = safe / 3_600_000L
        val m = (safe % 3_600_000L) / 60_000L
        val s = (safe % 60_000L) / 1_000L
        val milli = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", h, m, s, milli)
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

    private fun parseTtml(content: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        val pRegex = Regex(
            """<p\b([^>]*)>(.*?)</p>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        val beginRegex = Regex("""begin\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
        val endRegex = Regex("""end\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
        val durRegex = Regex("""dur\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)

        for (match in pRegex.findAll(content)) {
            val attrs = match.groupValues[1]
            val bodyRaw = match.groupValues[2]
            val beginStr = beginRegex.find(attrs)?.groupValues?.get(1) ?: continue
            val startMs = parseTtmlTimeMs(beginStr) ?: continue
            val endStr = endRegex.find(attrs)?.groupValues?.get(1)
            val durStr = durRegex.find(attrs)?.groupValues?.get(1)
            val endMs = when {
                endStr != null -> parseTtmlTimeMs(endStr)
                durStr != null -> parseTtmlTimeMs(durStr)?.let { startMs + it }
                else -> null
            } ?: continue
            if (endMs <= startMs) continue

            val text = bodyRaw
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(Cue(startMs = startMs, endMs = endMs, text = text))
            }
        }
        return cues
    }

    private fun parseTtmlTimeMs(raw: String): Long? {
        val clean = raw.trim()
        if (clean.endsWith("ms", ignoreCase = true)) {
            return clean.dropLast(2).toDoubleOrNull()?.toLong()
        }
        if (clean.endsWith("s", ignoreCase = true)) {
            return clean.dropLast(1).toDoubleOrNull()?.let { (it * 1000.0).toLong() }
        }
        return parseTimestampMs(clean)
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
