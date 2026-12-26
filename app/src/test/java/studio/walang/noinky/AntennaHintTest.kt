package studio.walang.noinky

import org.junit.Assert.assertEquals
import org.junit.Test

class AntennaHintTest {
    @Test fun millimetresBecomeCentimetres() = assertEquals(", about 4 cm from the top", antennaHint(160, 120))

    @Test fun pixelsAreNotReadAsMillimetres() = assertEquals(", a little above the middle", antennaHint(2414, 1510))

    @Test fun nonsenseGivesNoHint() {
        assertEquals("", antennaHint(0, 0))
        assertEquals("", antennaHint(160, 200))
    }
}
