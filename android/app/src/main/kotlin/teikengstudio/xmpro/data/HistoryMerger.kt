package teikengstudio.xmpro.data

import teikengstudio.xmpro.model.HistoryRecord
import teikengstudio.xmpro.model.PlayPosition
import teikengstudio.xmpro.model.Track

/**
 * Merges cloud listening history with locally remembered device positions so
 * recently played audiobooks always appear immediately at the top of the
 * History tab, even when cloud sync is delayed, fails, or runs offline.
 */
object HistoryMerger {
    fun merge(
        cloud: List<HistoryRecord>,
        localPositions: Map<String, List<PlayPosition>>,
    ): List<HistoryRecord> {
        val byKey = LinkedHashMap<String, HistoryRecord>()

        fun keyOf(track: Track): String = track.albumKey.ifEmpty { track.id }

        for (record in cloud) {
            val key = keyOf(record.track)
            val existing = byKey[key]
            if (existing == null || record.updatedAt > existing.updatedAt) {
                byKey[key] = record
            }
        }

        for ((albumKey, rows) in localPositions) {
            val newest = rows.maxByOrNull { it.at } ?: continue
            val key = albumKey.ifEmpty { keyOf(newest.track) }
            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = HistoryRecord(
                    track = newest.track,
                    positionSeconds = newest.positionSeconds,
                    updatedAt = newest.at,
                )
            } else if (newest.at > existing.updatedAt) {
                // Keep richer metadata (cover, album title, duration) from the
                // cloud row when the local snapshot is missing any of them.
                val localTrack = newest.track
                val cloudTrack = existing.track
                val mergedTrack = if (
                    localTrack.album.isEmpty() ||
                    localTrack.coverUrl.isNullOrEmpty() ||
                    (localTrack.duration <= 0.0 && localTrack.id == cloudTrack.id && cloudTrack.duration > 0.0)
                ) {
                    Track(
                        rawId = localTrack.number,
                        title = localTrack.title.ifEmpty { cloudTrack.title },
                        artist = localTrack.artist.ifEmpty { cloudTrack.artist },
                        album = localTrack.album.ifEmpty { cloudTrack.album },
                        albumId = localTrack.albumKey.ifEmpty { cloudTrack.albumKey },
                        duration = if (localTrack.duration > 0.0) {
                            localTrack.duration
                        } else if (localTrack.id == cloudTrack.id) {
                            cloudTrack.duration
                        } else {
                            0.0
                        },
                        coverUrl = localTrack.coverUrl?.takeIf { it.isNotEmpty() } ?: cloudTrack.coverUrl,
                        raw = localTrack.raw,
                    )
                } else {
                    localTrack
                }
                byKey[key] = HistoryRecord(
                    track = mergedTrack,
                    positionSeconds = newest.positionSeconds,
                    updatedAt = newest.at,
                )
            }
        }

        return byKey.values.sortedByDescending { it.updatedAt }
    }
}
