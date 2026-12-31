package teikengstudio.xmpro.model

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/** A single word-level timestamp inside a timed AI manuscript segment. */
@Immutable
data class ManuscriptWord(
    val word: String,
    val startMs: Long,
    val endMs: Long,
)

/** One sentence/paragraph segment with start/end timestamps and optional word pieces. */
@Immutable
data class ManuscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<ManuscriptWord> = emptyList(),
) {
    /** Binary-searches the latest spoken word index for [positionMs], or -1 if before the first word. */
    fun activeWordIndex(positionMs: Long): Int {
        if (words.isEmpty() || positionMs < 0L) return -1
        var low = 0
        var high = words.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (positionMs < words[mid].startMs) {
                high = mid - 1
            } else {
                result = mid
                low = mid + 1
            }
        }
        return result
    }
}

/** Track manuscript: either word-timed AI transcript or plain fallback text paragraphs. */
@Immutable
data class Manuscript(
    val trackId: String,
    val isTimed: Boolean,
    val segments: List<ManuscriptSegment> = emptyList(),
    val paragraphs: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = segments.isEmpty() && paragraphs.isEmpty()

    fun fullPlainText(): String = if (isTimed) {
        segments.joinToString("\n") { it.text }
    } else {
        paragraphs.joinToString("\n\n")
    }

    /** Binary-searches the active segment index for [positionMs], or -1 if before the first segment. */
    fun activeSegmentIndex(positionMs: Long): Int {
        if (segments.isEmpty()) return -1
        var low = 0
        var high = segments.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val seg = segments[mid]
            if (positionMs < seg.startMs) {
                high = mid - 1
            } else {
                result = mid
                low = mid + 1
            }
        }
        return result
    }

    companion object {
        /** Parses compact normalized JSON produced by Rust `decrypt_and_parse_compact`. */
        fun fromCompactJson(trackId: String, compactJson: String): Manuscript? {
            val array = runCatching { JSONArray(compactJson) }.getOrNull() ?: return null
            val segments = ArrayList<ManuscriptSegment>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val start = item.optLong("s", 0L).coerceAtLeast(0L)
                val end = item.optLong("e", start).coerceAtLeast(start)
                val text = item.optString("t")
                if (text.isEmpty()) continue
                val rawWords = item.optJSONArray("w")
                val words = ArrayList<ManuscriptWord>(rawWords?.length() ?: 0)
                if (rawWords != null) {
                    for (wIdx in 0 until rawWords.length()) {
                        val wObj = rawWords.optJSONObject(wIdx) ?: continue
                        val token = wObj.optString("w")
                        if (token.isEmpty()) continue
                        val ws = wObj.optLong("s", start).coerceAtLeast(0L)
                        val we = wObj.optLong("e", ws).coerceAtLeast(ws)
                        words.add(ManuscriptWord(token, ws, we))
                    }
                }
                segments.add(ManuscriptSegment(start, end, text, words))
            }
            if (segments.isEmpty()) return null
            return Manuscript(trackId = trackId, isTimed = true, segments = segments)
        }

        fun fromTimedJson(trackId: String, rawJson: String): Manuscript? {
            val trimmed = rawJson.trim()
            val array = when {
                trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.getOrNull()
                trimmed.startsWith("{") -> {
                    val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
                    obj.optJSONArray("segments")
                        ?: obj.optJSONArray("data")
                        ?: obj.optJSONArray("list")
                }
                else -> null
            } ?: return null

            val segments = ArrayList<ManuscriptSegment>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val start = item.optLong("start", -1L).coerceAtLeast(0L)
                val end = item.optLong("end", start).coerceAtLeast(start)
                val rawWords = item.optJSONArray("wordPieces") ?: item.optJSONArray("words")
                val words = ArrayList<ManuscriptWord>(rawWords?.length() ?: 0)
                if (rawWords != null) {
                    for (wIdx in 0 until rawWords.length()) {
                        val wObj = rawWords.optJSONObject(wIdx) ?: continue
                        val token = wObj.optString("word")
                        if (token.isEmpty()) continue
                        val ws = wObj.optLong("start", start).coerceAtLeast(0L)
                        val we = wObj.optLong("end", ws).coerceAtLeast(ws)
                        words.add(ManuscriptWord(token, ws, we))
                    }
                }
                val text = item.optString("text").trim()
                    .ifEmpty { words.joinToString("") { it.word }.trim() }
                if (text.isEmpty()) continue
                segments.add(
                    ManuscriptSegment(
                        startMs = start,
                        endMs = end,
                        text = text,
                        words = words,
                    ),
                )
            }
            if (segments.isEmpty()) return null
            return Manuscript(trackId = trackId, isTimed = true, segments = mergeShortSegments(segments))
        }

        private fun endsWithSentenceBreak(text: String): Boolean {
            val last = text.trimEnd().lastOrNull() ?: return false
            return last in charArrayOf('。', '！', '？', '…', '.', '!', '?', '”', '」', '』')
        }

        private fun mergeShortSegments(raw: List<ManuscriptSegment>): List<ManuscriptSegment> {
            val out = ArrayList<ManuscriptSegment>(raw.size)
            for (seg in raw) {
                val prev = out.lastOrNull()
                val canMerge = if (prev != null) {
                    val gap = seg.startMs - prev.endMs
                    val combinedDur = maxOf(prev.endMs, seg.endMs) - prev.startMs
                    val sentenceDone = prev.text.length >= 45 && endsWithSentenceBreak(prev.text)
                    !sentenceDone &&
                        gap < 2_500L &&
                        prev.text.length + seg.text.length <= 95 &&
                        combinedDur <= 18_000L
                } else {
                    false
                }
                if (canMerge && prev != null) {
                    val mergedWords = ArrayList<ManuscriptWord>(prev.words.size + seg.words.size + 2)
                    if (prev.words.isEmpty() && seg.words.isNotEmpty()) {
                        mergedWords.add(ManuscriptWord(prev.text, prev.startMs, prev.endMs))
                    } else {
                        mergedWords.addAll(prev.words)
                    }
                    if (seg.words.isNotEmpty()) {
                        mergedWords.addAll(seg.words)
                    } else if (mergedWords.isNotEmpty()) {
                        mergedWords.add(ManuscriptWord(seg.text, seg.startMs, seg.endMs))
                    }
                    val needSpace = prev.text.lastOrNull()?.isLetterOrDigit() == true &&
                        prev.text.last().code < 128 &&
                        seg.text.firstOrNull()?.isLetterOrDigit() == true &&
                        seg.text.first().code < 128
                    val text = if (needSpace) "${prev.text} ${seg.text}" else prev.text + seg.text
                    out[out.lastIndex] = ManuscriptSegment(
                        startMs = prev.startMs,
                        endMs = maxOf(prev.endMs, seg.endMs),
                        text = text,
                        words = mergedWords,
                    )
                } else {
                    out.add(seg)
                }
            }
            return out
        }

        fun fromRichHtml(trackId: String, html: String): Manuscript? {
            if (html.isBlank()) return null
            val cleaned = html
                .replace(Regex("""(?i)<br\s*/?>"""), "\n")
                .replace(Regex("""(?i)</p\s*>"""), "\n\n")
                .replace(Regex("""(?i)</div\s*>"""), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
            val paragraphs = cleaned
                .split(Regex("""\n{2,}"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (paragraphs.isEmpty()) return null
            return Manuscript(trackId = trackId, isTimed = false, paragraphs = paragraphs)
        }
    }
}
