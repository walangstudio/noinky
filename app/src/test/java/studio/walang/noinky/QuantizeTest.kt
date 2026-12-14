package studio.walang.noinky

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class QuantizeTest {
    private val palette = intArrayOf(0x000000, 0xFFFFFF, 0xC81E1E, 0xF0C800)

    @Test fun solidColoursMapToTheirInk() {
        val px = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFD02020.toInt(), 0xFFF8D000.toInt())
        assertArrayEquals(byteArrayOf(0, 1, 2, 3), quantize(px, 4, 1, palette, diffuse = false))
    }

    @Test fun blackAndWhiteKeepsSaturatedColourAsShade() {
        val red = IntArray(100 * 100) { 0xFFFF0000.toInt() }
        val white = quantize(red, 100, 100, intArrayOf(0x000000, 0xFFFFFF)).count { it == 1.toByte() }
        assertEquals(0.30, white / 10000.0, 0.03)
    }

    @Test fun rotateNudgeClosesGapsOnlyOnCoveringAxes() {
        assertEquals(-100f, nudge(100f, 800f, 600), 0f)
        assertEquals(50f, nudge(-150f, 550f, 600), 0f)
        assertEquals(-100f, nudge(100f, 699.9999f, 600), 0.001f)
        assertEquals(0f, nudge(100f, 500f, 600), 0f)
    }
}
