package studio.walang.noinky.device

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Size detection and framebuffer layout for 4-colour panels other than the 200x200 keychain. */
class AutoSizeTest {

    private val noMode = "9000".unhex()

    /** 00D1 response with only the A0 tag: flags, colour mode, rows per block, height x 2, width. */
    private fun info(mode: Int, heightRaw: Int, width: Int) = byteArrayOf(
        0xA0.toByte(), 7, 0xF0.toByte(), mode.toByte(), 0x20,
        (heightRaw shr 8).toByte(), heightRaw.toByte(), (width shr 8).toByte(), width.toByte(),
        0x90.toByte(), 0,
    )

    @Test fun readsLandscape400x300() {
        assertEquals(BwryProtocol.Config(400, 300, flipH = false, flipV = false, hasPower = false), BwryProtocol.parseConfig(info(0x07, 600, 400), noMode))
    }

    @Test fun swapsPortraitNumbersAndRotatesWidePanels() {
        // A 296x128 card reports 128 wide by 296 tall.
        val cfg = BwryProtocol.parseConfig(info(0x07, 592, 128), noMode)!!
        assertEquals(296, cfg.width)
        assertEquals(128, cfg.height)
        assertEquals(true, cfg.rotated)
        assertEquals(false, cfg.flipH)
        assertEquals(false, cfg.flipV)
    }

    @Test fun flips250x128() {
        val cfg = BwryProtocol.parseConfig(info(0x07, 256, 250), noMode)!!
        assertEquals(250 to 128, cfg.width to cfg.height)
        assertEquals(true, cfg.rotated)
        assertEquals(true, cfg.flipV)
    }

    @Test fun swappedButNotRotatedIsMirrored() {
        // Portrait numbers for a panel not known to be rotated: mirrored instead.
        val cfg = BwryProtocol.parseConfig(info(0x07, 800, 300), noMode)!!
        assertEquals(400 to 300, cfg.width to cfg.height)
        assertEquals(false, cfg.rotated)
        assertEquals(true, cfg.flipH)
    }

    @Test fun refusesTwoColourAndUnknownModes() {
        assertNull(BwryProtocol.parseConfig(info(0x01, 296, 128), noMode))
        assertNull(BwryProtocol.parseConfig(info(0x47, 400, 300), noMode))
        assertNull(BwryProtocol.parseConfig(info(0x07, 0, 0), noMode))
        assertNull(BwryProtocol.parseConfig("6A82".unhex(), noMode))
    }

    @Test fun olderFirmwareKeepsOrientationBits() {
        val mode = "345F636F6C6F722053637265656E9000".unhex()
        val cfg = BwryProtocol.parseConfig(info(0x87, 400, 200), mode)!!
        assertEquals(200 to 200, cfg.width to cfg.height)
        assertEquals(true, cfg.flipH)
        assertEquals(false, cfg.flipV)
    }

    @Test fun padsRowsOnTheRightBeforeReadingRightToLeft() {
        // 5 pixels wide: two bytes per row; byte 0 holds the 3 padding slots and the last pixel.
        val cfg = BwryProtocol.Config(5, 1, flipH = false, flipV = false, hasPower = false)
        // indices: white, black, black, black, red  -> codes 1,0,0,0,3
        val packed = BwryProtocol.pack(cfg, byteArrayOf(1, 0, 0, 0, 2))
        // Padded row (left to right): 1 0 0 0 3 _ _ _ ; read right-to-left: [_,_,_,3] then [0,0,0,1]
        assertArrayEquals(byteArrayOf(0b00_00_00_11, 0b00_00_00_01), packed)
    }

    @Test fun rotatesClockwiseIntoTheFramebuffer() {
        // Logical 4x2 image, rows: [0 1 0 0] / [0 0 0 0] (one white pixel at x=1, y=0).
        val cfg = BwryProtocol.Config(4, 2, flipH = false, flipV = false, hasPower = false, rotated = true)
        val packed = BwryProtocol.pack(cfg, byteArrayOf(0, 1, 0, 0, 0, 0, 0, 0))
        // Framebuffer is 2 wide x 4 tall, one byte per row. Clockwise: logical (1,0) lands at fb row 1, col 1 (right edge).
        assertEquals(4, packed.size)
        // Row 1 padded: [p(0,1) p(1,1) _ _] = [0 1 _ _]; read right-to-left -> slots: _,_,1,0 -> code 1 in slot 2 (bits 2-3).
        assertArrayEquals(byteArrayOf(0, 0b00_00_01_00, 0, 0), packed)
    }

    @Test fun keychainLayoutIsUnchanged() {
        val cfg = BwryProtocol.Config(200, 200, flipH = false, flipV = false, hasPower = false)
        val idx = ByteArray(200 * 200) { (it % 4).toByte() }
        val packed = BwryProtocol.pack(cfg, idx)
        assertEquals(10_000, packed.size)
        // Row 0 read right-to-left: pixels 199,198,197,196 = indices 3,2,1,0 -> codes 2,3,1,0.
        assertEquals(0b10_11_01_00.toByte(), packed[0])
    }
}
