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
            return Manuscript(trackId = trackId, isTimed = true, segments = segments)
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
