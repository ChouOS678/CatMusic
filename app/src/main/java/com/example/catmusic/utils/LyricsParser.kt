package com.example.catmusic.utils

import com.example.catmusic.bean.LyricBean
import java.util.regex.Pattern

object LyricsParser {
    private val timeTag = Pattern.compile("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})]")

    fun parse(raw: String): List<LyricBean> {
        if (raw.isBlank()) return emptyList()

        val result = ArrayList<LyricBean>(128)
        raw.lineSequence().forEach { line ->
            val matcher = timeTag.matcher(line)
            val times = ArrayList<Int>(2)
            var lastEnd = 0
            while (matcher.find()) {
                val min = matcher.group(1)?.toIntOrNull() ?: continue
                val sec = matcher.group(2)?.toIntOrNull() ?: continue
                val msStr = matcher.group(3) ?: continue
                val ms = if (msStr.length == 2) (msStr.toIntOrNull() ?: 0) * 10 else (msStr.toIntOrNull() ?: 0)
                times.add(min * 60 * 1000 + sec * 1000 + ms)
                lastEnd = matcher.end()
            }
            if (times.isEmpty()) return@forEach
            val text = line.substring(lastEnd).trim().ifBlank { "…" }
            times.forEach { t -> result.add(LyricBean(t, text)) }
        }

        result.sortBy { it.startPoint }
        return result
    }

    fun currentLine(lyrics: List<LyricBean>, positionMs: Long): String? {
        if (lyrics.isEmpty()) return null
        val pos = positionMs.coerceAtLeast(0L).toInt()
        var lo = 0
        var hi = lyrics.lastIndex
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val t = lyrics[mid].startPoint
            if (t <= pos) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return lyrics.getOrNull(best)?.lyric
    }

    fun currentIndex(lyrics: List<LyricBean>, positionMs: Long): Int {
        if (lyrics.isEmpty()) return -1
        val pos = positionMs.coerceAtLeast(0L).toInt()
        var lo = 0
        var hi = lyrics.lastIndex
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val t = lyrics[mid].startPoint
            if (t <= pos) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return best
    }
}
