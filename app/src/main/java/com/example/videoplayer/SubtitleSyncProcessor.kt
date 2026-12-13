package com.example.videoplayer

data class TimedSubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * Parses SRT, WebVTT, and ASS/SSA subtitle text files and queries active cues with a user-controlled
 * synchronization offset (`offsetMs`: positive values advance subtitle appearance earlier, negative delay later;
 * effective cue time = positionMs + offsetMs).
 */
object SubtitleSyncProcessor {

    private val srtTimeRegex = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val vttShortTimeRegex = Regex(
        """(\d{1,2}):(\d{2})[.](\d{1,3})"""
    )
    private val assDialogueRegex = Regex(
        """^Dialogue:\s*\d+,(\d+:\d{2}:\d{2}\.\d{1,2}),(\d+:\d{2}:\d{2}\.\d{1,2}),[^,]*,[^,]*,\d+,\d+,\d+,[^,]*,(.*)$"""
    )

    fun parse(rawText: String): List<TimedSubtitleCue> {
        val normalized = rawText
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        if (normalized.isBlank()) return emptyList()

        return when {
            normalized.contains("[Script Info]", ignoreCase = true) ||
                normalized.lines().any { it.startsWith("Dialogue:", ignoreCase = true) } -> {
                parseAss(normalized)
            }
            normalized.trimStart().startsWith("WEBVTT", ignoreCase = true) -> {
                parseSrtOrVtt(normalized)
            }
            else -> parseSrtOrVtt(normalized)
        }
    }

    fun activeTextsAt(
        cues: List<TimedSubtitleCue>,
        positionMs: Long,
        offsetMs: Long
    ): List<String> {
        if (cues.isEmpty()) return emptyList()
        val shifted = positionMs + offsetMs
        if (shifted < 0L) return emptyList()
        return cues.asSequence()
            .filter { shifted in it.startMs..it.endMs }
            .map { it.text }
            .toList()
    }

    private fun parseSrtOrVtt(text: String): List<TimedSubtitleCue> {
        val blocks = text.split(Regex("\n\\s*\n"))
        val result = ArrayList<TimedSubtitleCue>(blocks.size)
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val firstUpper = lines.first().uppercase()
            if (firstUpper.startsWith("WEBVTT") || firstUpper.startsWith("NOTE") || firstUpper.startsWith("STYLE")) {
                continue
            }
            val timingIdx = lines.indexOfFirst { it.contains("-->") }
            if (timingIdx < 0) continue
            val timingParts = lines[timingIdx].split("-->")
            if (timingParts.size < 2) continue

            val startMs = parseTimestampMs(timingParts[0].trim()) ?: continue
            val endToken = timingParts[1].trim().split(Regex("\\s+")).firstOrNull().orEmpty()
            val endMs = parseTimestampMs(endToken) ?: continue
            if (endMs < startMs) continue

            val bodyLines = lines.drop(timingIdx + 1)
                .map { stripTags(it).trim() }
                .filter { it.isNotBlank() }
            if (bodyLines.isNotEmpty()) {
                result += TimedSubtitleCue(
                    startMs = startMs,
                    endMs = endMs,
                    text = bodyLines.joinToString("\n")
                )
            }
        }
        return result.sortedBy { it.startMs }
    }

    private fun parseAss(text: String): List<TimedSubtitleCue> {
        val result = ArrayList<TimedSubtitleCue>()
        for (rawLine in text.lines()) {
            val match = assDialogueRegex.find(rawLine.trim()) ?: continue
            val startMs = parseAssTimestampMs(match.groupValues[1]) ?: continue
            val endMs = parseAssTimestampMs(match.groupValues[2]) ?: continue
            if (endMs < startMs) continue
            val cleanedBody = match.groupValues[3]
                .replace("\\N", "\n")
                .replace("\\n", "\n")
                .replace(Regex("""\{[^}]*\}"""), "")
                .trim()
            if (cleanedBody.isNotBlank()) {
                result += TimedSubtitleCue(startMs, endMs, cleanedBody)
            }
        }
        return result.sortedBy { it.startMs }
    }

    internal fun parseTimestampMs(raw: String): Long? {
        srtTimeRegex.find(raw)?.let { m ->
            val h = m.groupValues[1].toLongOrNull() ?: return null
            val min = m.groupValues[2].toLongOrNull() ?: return null
            val sec = m.groupValues[3].toLongOrNull() ?: return null
            val msRaw = m.groupValues[4].padEnd(3, '0').take(3).toLongOrNull() ?: return null
            return ((h * 3600L) + (min * 60L) + sec) * 1000L + msRaw
        }
        vttShortTimeRegex.find(raw)?.let { m ->
            val min = m.groupValues[1].toLongOrNull() ?: return null
            val sec = m.groupValues[2].toLongOrNull() ?: return null
            val msRaw = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: return null
            return ((min * 60L) + sec) * 1000L + msRaw
        }
        return null
    }

    private fun parseAssTimestampMs(raw: String): Long? {
        val parts = raw.split(':', '.')
        if (parts.size != 4) return null
        val h = parts[0].toLongOrNull() ?: return null
        val min = parts[1].toLongOrNull() ?: return null
        val sec = parts[2].toLongOrNull() ?: return null
        val centi = parts[3].padEnd(2, '0').take(2).toLongOrNull() ?: return null
        return ((h * 3600L) + (min * 60L) + sec) * 1000L + (centi * 10L)
    }

    private fun stripTags(line: String): String =
        line.replace(Regex("""<[^>]+>"""), "")
}
