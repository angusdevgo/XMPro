package teikengstudio.xmpro.data

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * In-memory ring buffer for runtime diagnostics (HTTP requests, playback skips, errors).
 *
 * Strictly redacts credentials, tokens, cookies, phone numbers and signed URLs before
 * storing or exporting so logs can be shared safely without leaking secrets.
 */
object AppLogger {
    private const val MAX_ENTRIES = 400
    private val lock = Any()
    private val entries = ArrayDeque<String>(MAX_ENTRIES)
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    private val secretPatterns = listOf(
        Regex("""(?i)(1&_token|cookie2?|x-tk|token|authorization|password|verificationCode|sign|signature)\s*[=:]\s*[^&\s;,"}]+"""),
        Regex("""(?i)(device_?id)\s*[=:]\s*[^&\s;,"}]+"""),
        Regex("""(?<!\d)1[3-9]\d{9}(?!\d)"""),
    )

    fun record(tag: String, message: String) {
        val safe = redact(message).take(260)
        val stamp = synchronized(timeFormat) { timeFormat.format(Date()) }
        val line = "$stamp [$tag] $safe"
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) entries.removeFirst()
            entries.addLast(line)
        }
    }

    fun http(method: String, path: String, code: Int, durationMs: Long, note: String = "") {
        val cleanPath = path.substringBefore('?')
        val suffix = if (note.isNotEmpty()) " (${redact(note).take(80)})" else ""
        record("HTTP", "$method $cleanPath -> $code in ${durationMs}ms$suffix")
    }

    fun export(appVersion: String): String {
        val snapshot = synchronized(lock) { entries.toList() }
        return buildString {
            appendLine("=== XMPro 运行日志（已脱敏） ===")
            appendLine("版本: $appVersion")
            appendLine("条数: ${snapshot.size}")
            appendLine("时间: ${synchronized(timeFormat) { timeFormat.format(Date()) }}")
            appendLine()
            if (snapshot.isEmpty()) {
                appendLine("（暂无运行记录）")
            } else {
                snapshot.forEach { appendLine(it) }
            }
        }
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }

    internal fun redact(raw: String): String {
        var result = raw.replace('\n', ' ').replace('\r', ' ')
        for (pattern in secretPatterns) {
            result = pattern.replace(result) { match ->
                val text = match.value
                val sep = text.indexOfFirst { it == '=' || it == ':' }
                if (sep > 0) "${text.substring(0, sep + 1)}***" else "***"
            }
        }
        return result
    }
}
