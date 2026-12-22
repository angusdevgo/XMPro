package teikengstudio.xmpro.ui

/** Listening time in hours and minutes; never a bare minute count. */
fun formatListeningTime(seconds: Int): String {
    if (seconds <= 0) return "0 分"
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return when {
        hours > 0 && minutes > 0 -> "$hours 小时 $minutes 分"
        hours > 0 -> "$hours 小时"
        else -> "$minutes 分"
    }
}

/** Codec label for a resolved stream, e.g. m4a_128 -> "AAC 128k". */
fun formatQuality(type: String): String = when (type.lowercase()) {
    "m4a_128" -> "AAC 128k"
    "m4a_64" -> "AAC 64k"
    "m4a_24" -> "AAC 24k"
    "mp3_64" -> "MP3 64k"
    "mp3_32" -> "MP3 32k"
    else -> ""
}

/** Concise user-facing tier name for player badges and chips. */
fun qualityShortLabel(type: String): String = when (type.lowercase()) {
    "auto" -> "自动"
    "m4a_128" -> "高清"
    "m4a_64" -> "标准"
    "mp3_64" -> "省流"
    "mp3_32" -> "流畅"
    "m4a_24" -> "极速"
    "本地文件" -> "离线"
    else -> ""
}

data class AudioQualityOption(
    val id: String,
    val label: String,
    val spec: String,
    val detail: String,
)

/** Shared quality tiers used across Player, Settings, and Downloads. */
val AUDIO_QUALITY_OPTIONS: List<AudioQualityOption> = listOf(
    AudioQualityOption(
        id = "auto",
        label = "自动",
        spec = "自适应",
        detail = "Wi-Fi 优先高清，移动网络优先标准省流",
    ),
    AudioQualityOption(
        id = "m4a_128",
        label = "高清",
        spec = "AAC 128k · 约 58 MB/时",
        detail = "细节丰富，适合音乐与精品广播剧",
    ),
    AudioQualityOption(
        id = "m4a_64",
        label = "标准",
        spec = "AAC 64k · 约 29 MB/时",
        detail = "人声清晰且流量适中，听书推荐",
    ),
    AudioQualityOption(
        id = "mp3_64",
        label = "省流",
        spec = "MP3 64k · 约 29 MB/时",
        detail = "通用编码，老旧设备与蓝牙兼容性佳",
    ),
    AudioQualityOption(
        id = "mp3_32",
        label = "流畅",
        spec = "MP3 32k · 约 15 MB/时",
        detail = "极省流量，弱网与地铁环境加载更快",
    ),
)
