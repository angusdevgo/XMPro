package teikengstudio.xmpro.data

import kotlin.test.Test
import kotlin.test.assertEquals
import teikengstudio.xmpro.model.HistoryRecord
import teikengstudio.xmpro.model.PlayPosition
import teikengstudio.xmpro.model.Track

class HistoryMergerTest {

    private fun track(
        number: String,
        albumId: String,
        title: String = "第 $number 集",
        album: String = "专辑 $albumId",
        coverUrl: String? = "https://img.example/$albumId.jpg",
        duration: Double = 600.0,
    ) = Track(
        rawId = number,
        title = title,
        album = album,
        albumId = albumId,
        duration = duration,
        coverUrl = coverUrl,
    )

    @Test
    fun `local-only newly played book appears at top ahead of older cloud history`() {
        val cloud = listOf(
            HistoryRecord(track("101", "1000"), positionSeconds = 120.0, updatedAt = 1_000L),
        )
        val local = mapOf(
            "2000" to listOf(
                PlayPosition(track("201", "2000", title = "《神秘复苏》第0189集"), positionSeconds = 320.0, at = 5_000L),
            ),
        )

        val merged = HistoryMerger.merge(cloud, local)

        assertEquals(2, merged.size)
        assertEquals("2000", merged[0].track.albumKey)
        assertEquals("201", merged[0].track.number)
        assertEquals(320.0, merged[0].positionSeconds)
        assertEquals(5_000L, merged[0].updatedAt)
        assertEquals("1000", merged[1].track.albumKey)
    }

    @Test
    fun `newer local position overrides stale cloud row for same album without duplicating`() {
        val cloud = listOf(
            HistoryRecord(track("101", "1000"), positionSeconds = 50.0, updatedAt = 1_000L),
        )
        val local = mapOf(
            "1000" to listOf(
                PlayPosition(track("102", "1000"), positionSeconds = 240.0, at = 3_000L),
                PlayPosition(track("101", "1000"), positionSeconds = 50.0, at = 1_000L),
            ),
        )

        val merged = HistoryMerger.merge(cloud, local)

        assertEquals(1, merged.size)
        assertEquals("102", merged[0].track.number)
        assertEquals(240.0, merged[0].positionSeconds)
        assertEquals(3_000L, merged[0].updatedAt)
    }

    @Test
    fun `newer cloud row wins over older local position`() {
        val cloud = listOf(
            HistoryRecord(track("105", "1000"), positionSeconds = 400.0, updatedAt = 9_000L),
        )
        val local = mapOf(
            "1000" to listOf(
                PlayPosition(track("102", "1000"), positionSeconds = 80.0, at = 2_000L),
            ),
        )

        val merged = HistoryMerger.merge(cloud, local)

        assertEquals(1, merged.size)
        assertEquals("105", merged[0].track.number)
        assertEquals(400.0, merged[0].positionSeconds)
        assertEquals(9_000L, merged[0].updatedAt)
    }

    @Test
    fun `newer local position inherits missing cover and album title from cloud row`() {
        val cloud = listOf(
            HistoryRecord(
                track("101", "1000", album = "诡秘之主", coverUrl = "https://img.example/lord.jpg", duration = 900.0),
                positionSeconds = 20.0,
                updatedAt = 1_000L,
            ),
        )
        val local = mapOf(
            "1000" to listOf(
                PlayPosition(
                    track("101", "1000", album = "", coverUrl = null, duration = 0.0),
                    positionSeconds = 350.0,
                    at = 4_000L,
                ),
            ),
        )

        val merged = HistoryMerger.merge(cloud, local)

        assertEquals(1, merged.size)
        assertEquals("诡秘之主", merged[0].track.album)
        assertEquals("https://img.example/lord.jpg", merged[0].track.coverUrl)
        assertEquals(900.0, merged[0].track.duration)
        assertEquals(350.0, merged[0].positionSeconds)
    }
}
