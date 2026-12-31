package teikengstudio.xmpro.data

import org.json.JSONObject

/**
 * Per-album playback overrides stored under `settings.playback.albumOverrides.<albumId>`.
 * Any null field inherits the global setting.
 */
data class AlbumPlaybackOverride(
    val skipEnabled: Boolean? = null,
    val skipMode: String? = null,
    val introSeconds: Int? = null,
    val outroSeconds: Int? = null,
    val speed: Float? = null,
    val volume: Float? = null,
) {
    val hasSkipOverride: Boolean
        get() = skipEnabled != null || skipMode != null || introSeconds != null || outroSeconds != null

    val isEmpty: Boolean
        get() = !hasSkipOverride && speed == null && volume == null

    fun withoutSkip(): AlbumPlaybackOverride = copy(
        skipEnabled = null,
        skipMode = null,
        introSeconds = null,
        outroSeconds = null,
    )

    fun toJson(): JSONObject = JSONObject().apply {
        skipEnabled?.let { put("skipEnabled", it) }
        skipMode?.let { put("skipMode", it) }
        introSeconds?.let { put("introSeconds", it.coerceIn(0, MAX_SKIP_SECONDS)) }
        outroSeconds?.let { put("outroSeconds", it.coerceIn(0, MAX_SKIP_SECONDS)) }
        speed?.let { put("speed", it.coerceIn(0.5f, 3f).toDouble()) }
        volume?.let { put("volume", it.coerceIn(0f, 1f).toDouble()) }
    }

    companion object {
        fun fromJson(obj: JSONObject): AlbumPlaybackOverride {
            val enabled = if (obj.has("skipEnabled") && !obj.isNull("skipEnabled")) {
                obj.optBoolean("skipEnabled")
            } else {
                null
            }
            val mode = obj.optString("skipMode").takeIf { it.isNotEmpty() }
            val intro = if (obj.has("introSeconds") && !obj.isNull("introSeconds")) {
                obj.optInt("introSeconds").coerceIn(0, MAX_SKIP_SECONDS)
            } else {
                null
            }
            val outro = if (obj.has("outroSeconds") && !obj.isNull("outroSeconds")) {
                obj.optInt("outroSeconds").coerceIn(0, MAX_SKIP_SECONDS)
            } else {
                null
            }
            val speed = if (obj.has("speed") && !obj.isNull("speed")) {
                obj.optDouble("speed").toFloat().takeIf { it.isFinite() }?.coerceIn(0.5f, 3f)
            } else {
                null
            }
            val volume = if (obj.has("volume") && !obj.isNull("volume")) {
                obj.optDouble("volume").toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            } else {
                null
            }
            return AlbumPlaybackOverride(
                skipEnabled = enabled,
                skipMode = mode,
                introSeconds = intro,
                outroSeconds = outro,
                speed = speed,
                volume = volume,
            )
        }
    }
}
