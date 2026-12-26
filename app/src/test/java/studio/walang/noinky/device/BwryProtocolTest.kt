package studio.walang.noinky.device

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BwryProtocolTest {

    // Captured from a real keychain.
    private val info = "A007F00720019000C8A10701120030FFFFFFB10108B20114B30100C004201EA001C10400000000D107011000000000009000".unhex()
    private val mode = "345F636F6C6F722053637265656E9000".unhex()

    @Test fun parsesRealKeychain() {
        assertEquals(BwryProtocol.Config(200, 200, flipH = false, flipV = false, hasPower = false), BwryProtocol.parseConfig(info, mode))
    }

    @Test fun keychainNeedsNoModeString() {
        // Colour mode 0x07 is enough on its own; the mode string only matters for older firmware.
        assertEquals(200, BwryProtocol.parseConfig(info, "9000".unhex())?.width)
    }

    @Test fun refusesUnknownLayout() {
        val other = info.copyOf().also { it[3] = 0x31 }
        assertNull(BwryProtocol.parseConfig(other, "9000".unhex()))
    }

    @Test fun packsTwoBitCodesMirroredMsbFirst() {
        val cfg = BwryProtocol.Config(4, 1, flipH = false, flipV = false, hasPower = false)
        // palette indices left..right: black, white, red, yellow -> codes 0,1,3,2, read right-to-left
        assertArrayEquals(byteArrayOf(0b10_11_01_00.toByte()), BwryProtocol.pack(cfg, byteArrayOf(0, 1, 2, 3)))
    }

    @Test fun sectionFramesSplitIntoChunks() {
        val apdus = BwryProtocol.sectionApdus(2, ByteArray(2500) { it.toByte() })
        val first = apdus.first()
        assertEquals("F0D30200FC0000", first.copyOf(7).hex())
        assertEquals(257, first.size)
        apdus.forEach { assert(it.size <= 257) }
        // chunk 0 = 2000 bytes -> 2012 LZO bytes -> 9 frames, chunk 1 = 500 -> 512 -> 3 frames
        assertEquals(12, apdus.size)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 1), apdus.map { it[3].toInt() })
    }

    // Writes LZO samples for the liblzo2 cross-check (scripts/lzo-check.sh).
    @Test fun writesLzoSamples() {
        val dir = java.io.File("build/lzo-check").apply { mkdirs() }
        for (n in listOf(4, 17, 238, 239, 254, 255, 256, 500, 1000, 2000)) {
            val raw = ByteArray(n) { (it * 31 + n).toByte() }
            java.io.File(dir, "$n.raw").writeBytes(raw)
            java.io.File(dir, "$n.lzo").writeBytes(BwryProtocol.lzoLiteral(raw))
        }
    }

    @Test fun refreshCarriesPowerUpDelayAndWaitMode() {
        assertEquals("F0D4858000", BwryProtocol.refreshApdu(0, withFlag = true).hex())
        assertEquals("F0D4A80000", BwryProtocol.refreshApdu(0, withFlag = false, delay = 40).hex())
    }
}
