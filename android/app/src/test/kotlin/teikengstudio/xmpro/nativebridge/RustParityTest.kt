package teikengstudio.xmpro.nativebridge

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import teikengstudio.xmpro.api.XmlyCrypto
import teikengstudio.xmpro.data.AppStorage
import teikengstudio.xmpro.model.Credentials
import teikengstudio.xmpro.model.Manuscript

class RustParityTest {
    @Test
    fun compactManuscriptParsingAndWordBinarySearch() {
        val compact = """
            [
              {"s":1000,"e":3500,"t":"你好世界","w":[
                {"w":"你好","s":1000,"e":2000},
                {"w":"世界","s":2000,"e":3500}
              ]},
              {"s":4000,"e":5200,"t":"继续播放","w":[
                {"w":"继续","s":4000,"e":4600},
                {"w":"播放","s":4600,"e":5200}
              ]}
            ]
        """.trimIndent()
        val parsed = Manuscript.fromCompactJson("570761658", compact)
        assertNotNull(parsed)
        assertTrue(parsed.isTimed)
        assertEquals(2, parsed.segments.size)
        assertEquals(0, parsed.activeSegmentIndex(1500L))
        assertEquals(1, parsed.activeSegmentIndex(4700L))

        val seg0 = parsed.segments[0]
        assertEquals(-1, seg0.activeWordIndex(500L))
        assertEquals(0, seg0.activeWordIndex(1000L))
        assertEquals(0, seg0.activeWordIndex(1999L))
        assertEquals(1, seg0.activeWordIndex(2000L))
        assertEquals(1, seg0.activeWordIndex(3499L))
    }

    @Test
    fun cryptoEnvelopeAndTicketRemainConsistent() {
        val plain = """{"trackId":123,"name":"有声书"}"""
        val enc = XmlyCrypto.encrypt(plain, XmlyCrypto.playKey)
        val dec = XmlyCrypto.decrypt(enc, XmlyCrypto.playKey)
        assertEquals(plain, dec)

        val creds = Credentials("12345&token", "device-001")
        val ticket = XmlyCrypto.freshTicket(creds, nowSeconds = 1_700_000_000L)
        assertTrue(ticket.startsWith("TAC"))
        assertTrue(ticket.length > 90)
    }

    @Test
    fun storageReadOnlyStateIsZeroCloneAndUpdatesAtomically() {
        val dir = Files.createTempDirectory("xmpro_readonly_test").toFile()
        try {
            val store = AppStorage.open(dir.absolutePath)
            val snap1 = store.readOnlyState()
            val snap2 = store.readOnlyState()
            assertSame(snap1, snap2)

            store.transaction { state ->
                val settings = state.optJSONObject("settings") ?: org.json.JSONObject().also { state.put("settings", it) }
                settings.put("updateMirror", "https://mirror.example")
            }
            val snap3 = store.readOnlyState()
            assertEquals("https://mirror.example", snap3.optJSONObject("settings")?.optString("updateMirror"))
            store.close()
        } finally {
            dir.deleteRecursively()
        }
    }
}
