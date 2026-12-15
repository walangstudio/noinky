package studio.walang.noinky.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcaProtocolTest {
    private fun panel(label: String) = NfcaProtocol.PANELS.single { it.label == label }
    private fun white(p: NfcaProtocol.Panel) = ByteArray(p.width * p.height) { 1 }

    @Test fun everyPanelUploadsItsWholeImageInEqualChunks() {
        for (p in NfcaProtocol.PANELS) {
            val data = NfcaProtocol.upload(p, white(p)).filter(NfcaProtocol::isData)
            val planes = if (p.red || p.label == "2.7\"") 2 else 1
            assertEquals(p.label, planes * ((p.cols + 7) / 8) * p.rows, data.sumOf { it.size - 3 })
            data.forEach { assertEquals(p.label, p.chunk, it[2].toInt()) }
        }
    }

    @Test fun blackPixelClearsItsBit() {
        val p = panel("4.2\"")
        val idx = white(p).also { it[1] = 0; it[400 + 8] = 0 }
        val plane = NfcaProtocol.plane(p, idx, 0)
        assertEquals("BF", plane.copyOf(1).hex())
        assertEquals("FF7F", plane.copyOfRange(50, 52).hex())
        assertEquals(2, plane.sumOf { 8 - Integer.bitCount(it.toInt() and 0xFF) })
    }

    @Test fun landscapeTopRightIsScannedFirst() {
        val p = panel("2.13\"")
        assertEquals(250 to 122, p.width to p.height)
        val plane = NfcaProtocol.plane(p, white(p).also { it[249] = 0; it[250 * 121] = 0 }, 0)
        assertEquals("7F", plane.copyOf(1).hex())
        // bottom-left = last row, pixel 121; the 6 padding bits stay white
        assertEquals("BF", plane.copyOfRange(249 * 16 + 15, 250 * 16).hex())
    }

    @Test fun keychainSendsRedInvertedAfterBlack() {
        val p = panel("1.54\" black/white/red")
        val f = NfcaProtocol.upload(p, white(p).also { it[0] = 2 })
        assertEquals(102, f.size)
        assertEquals("CD0564FF", f[0].copyOf(4).hex())
        assertEquals("CD04", f[50].hex())
        assertEquals("CD05648000", f[51].copyOf(5).hex())
        assertEquals("CD06", f[101].hex())
    }

    @Test fun onlyWritesToTheSelectedKindOfTag() {
        val uid = "WSDZ10m".toByteArray()
        assertTrue(NfcaProtocol.matches(panel("2.9\""), uid))
        assertFalse(NfcaProtocol.matches(panel("1.54\" black/white/red"), uid))
        assertFalse(NfcaProtocol.matches(panel("2.9\""), "04A1B2C3D4E5F6".unhex()))
    }
}
