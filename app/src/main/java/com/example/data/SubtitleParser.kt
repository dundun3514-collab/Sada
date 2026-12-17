package com.example.data

import java.util.Locale

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(300L)

    fun formattedRange(): String = "${formatTime(startMs)} --> ${formatTime(endMs)}"

    companion object {
        fun formatTime(ms: Long): String {
            val safe = ms.coerceAtLeast(0L)
            val hours = safe / 3_600_000L
            val minutes = (safe % 3_600_000L) / 60_000L
            val seconds = (safe % 60_000L) / 1_000L
            val millis = safe % 1_000L
            return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
        }
    }
}

data class ParsedImportContent(
    val formatLabel: String,
    val plainText: String,
    val cues: List<SubtitleCue>,
)

object SubtitleParser {
    private val SRT_TIME_REGEX = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val VTT_SHORT_TIME_REGEX = Regex(
        """(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(\d{2}):(\d{2})\.(\d{3})"""
    )
    private val ASS_DIALOGUE_REGEX = Regex(
        """^Dialogue:\s*\d+,(\d+:\d{2}:\d{2}\.\d{2}),(\d+:\d{2}:\d{2}\.\d{2}),[^,]*,[^,]*,\d+,\d+,\d+,[^,]*,(.*)$"""
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_TAG_REGEX = Regex("""\{[^}]*\}""")

    fun parse(rawContent: String, fileName: String? = null): ParsedImportContent {
        val cleaned = rawContent.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n").trim()
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()

        return when {
            ext == "srt" || SRT_TIME_REGEX.containsMatchIn(cleaned) && !cleaned.startsWith("WEBVTT") -> {
                val cues = parseSrtOrVtt(cleaned)
                ParsedImportContent(
                    formatLabel = "SRT 字幕 (${cues.size} 条)",
                    plainText = cues.joinToString("\n") { it.text },
                    cues = cues,
                )
            }
            ext == "vtt" || cleaned.startsWith("WEBVTT") -> {
                val cues = parseSrtOrVtt(cleaned.removePrefix("WEBVTT").trim())
                ParsedImportContent(
                    formatLabel = "WebVTT 字幕 (${cues.size} 条)",
                    plainText = cues.joinToString("\n") { it.text },
                    cues = cues,
                )
            }
            ext == "ass" || ext == "ssa" || cleaned.contains("[Events]") -> {
                val cues = parseAss(cleaned)
                ParsedImportContent(
                    formatLabel = "ASS/SSA 字幕 (${cues.size} 条)",
                    plainText = cues.joinToString("\n") { it.text },
                    cues = cues,
                )
            }
            else -> {
                val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
                ParsedImportContent(
                    formatLabel = "TXT 文本 (${lines.size} 行)",
                    plainText = cleaned,
                    cues = emptyList(),
                )
            }
        }
    }

    private fun parseSrtOrVtt(content: String): List<SubtitleCue> {
        val blocks = content.split(Regex("""\n\s*\n+"""))
        val cues = mutableListOf<SubtitleCue>()
        var idx = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue

            val timeLineIndex = lines.indexOfFirst {
                SRT_TIME_REGEX.containsMatchIn(it) || VTT_SHORT_TIME_REGEX.containsMatchIn(it)
            }
            if (timeLineIndex == -1) continue

            val timeLine = lines[timeLineIndex]
            val (startMs, endMs) = parseTimeRange(timeLine) ?: continue

            val bodyLines = lines.drop(timeLineIndex + 1)
                .map { HTML_TAG_REGEX.replace(it, "").trim() }
                .filter { it.isNotEmpty() }

            if (bodyLines.isNotEmpty()) {
                cues.add(
                    SubtitleCue(
                        index = idx++,
                        startMs = startMs,
                        endMs = endMs.coerceAtLeast(startMs + 300L),
                        text = bodyLines.joinToString(" "),
                    )
                )
            }
        }
        return cues
    }

    private fun parseAss(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        var idx = 1
        for (line in content.lines()) {
            val match = ASS_DIALOGUE_REGEX.matchEntire(line.trim()) ?: continue
            val startMs = parseAssTime(match.groupValues[1])
            val endMs = parseAssTime(match.groupValues[2])
            val text = ASS_TAG_REGEX.replace(match.groupValues[3], "")
                .replace("\\N", " ")
                .replace("\\n", " ")
                .trim()
            if (text.isNotEmpty()) {
                cues.add(
                    SubtitleCue(
                        index = idx++,
                        startMs = startMs,
                        endMs = endMs.coerceAtLeast(startMs + 300L),
                        text = text,
                    )
                )
            }
        }
        return cues
    }

    private fun parseTimeRange(line: String): Pair<Long, Long>? {
        val fullMatch = SRT_TIME_REGEX.find(line)
        if (fullMatch != null) {
            val g = fullMatch.groupValues
            val start = toMs(g[1].toLong(), g[2].toLong(), g[3].toLong(), padMillis(g[4]))
            val end = toMs(g[5].toLong(), g[6].toLong(), g[7].toLong(), padMillis(g[8]))
            return start to end
        }
        val shortMatch = VTT_SHORT_TIME_REGEX.find(line)
        if (shortMatch != null) {
            val g = shortMatch.groupValues
            val start = toMs(0L, g[1].toLong(), g[2].toLong(), g[3].toLong())
            val end = toMs(0L, g[4].toLong(), g[5].toLong(), g[6].toLong())
            return start to end
        }
        return null
    }

    private fun parseAssTime(raw: String): Long {
        val parts = raw.split(":", ".")
        if (parts.size != 4) return 0L
        val h = parts[0].toLongOrNull() ?: 0L
        val m = parts[1].toLongOrNull() ?: 0L
        val s = parts[2].toLongOrNull() ?: 0L
        val cs = parts[3].toLongOrNull() ?: 0L
        return toMs(h, m, s, cs * 10L)
    }

    private fun padMillis(raw: String): Long = when (raw.length) {
        1 -> raw.toLong() * 100L
        2 -> raw.toLong() * 10L
        else -> raw.take(3).toLong()
    }

    private fun toMs(h: Long, m: Long, s: Long, ms: Long): Long =
        h * 3_600_000L + m * 60_000L + s * 1_000L + ms

    fun detectScriptLanguage(text: String): ScriptLanguage {
        var hasArabic = false
        var hasCjk = false
        for (ch in text) {
            val code = ch.code
            if (code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFF) {
                hasArabic = true
            } else if (code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF) {
                hasCjk = true
            }
            if (hasArabic && hasCjk) return ScriptLanguage.BILINGUAL
        }
        return when {
            hasArabic -> ScriptLanguage.UYGHUR
            hasCjk -> ScriptLanguage.CHINESE
            else -> ScriptLanguage.AUTO
        }
    }
}
