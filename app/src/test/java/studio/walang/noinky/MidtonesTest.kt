package studio.walang.noinky

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MidtonesTest {
    private val px = intArrayOf(0xFF000000.toInt(), 0xFF808080.toInt(), 0xFFFFFFFF.toInt())

    @Test fun neutralLeavesPixelsAlone() = assertArrayEquals(px.copyOf(), midtones(px.copyOf(), 50))

    @Test fun lighterRaisesGreyButKeepsEnds() {
        val out = midtones(px.copyOf(), 100)
        assertTrue(out[0] == px[0] && out[2] == px[2])
        assertTrue((out[1] and 0xFF) > 0x80)
    }

    @Test fun darkerLowersGrey() = assertTrue((midtones(px.copyOf(), 0)[1] and 0xFF) < 0x80)

    @Test fun previewInksAreSofterThanPure() {
        val inks = paperInks(intArrayOf(0x000000, 0xFFFFFF, 0xC81E1E))
        assertTrue(inks[0] != 0x000000 && inks[1] != 0xFFFFFF && inks[2] == 0xC81E1E)
    }
}
