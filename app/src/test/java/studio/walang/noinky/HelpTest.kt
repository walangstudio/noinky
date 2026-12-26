package studio.walang.noinky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpTest {
    @Test fun testedPhonesGetTheirOwnNote() {
        assertTrue(phoneNote("Pixel 8").startsWith("Tested"))
        assertTrue(phoneNote("NE2215").startsWith("Tested"))
        // Other models with a similar name are different phones.
        assertNotEquals(phoneNote("Pixel 8"), phoneNote("Pixel 8a"))
    }

    @Test fun reportHoldsWhatTheCompatibilityListNeeds() = assertEquals(
        "InkTap 0.3.0\nPhone: Google Pixel 8\nAndroid: 17\nScreen: Magnet, 432x432\nLast message: Done",
        report("0.3.0", "Google", "Pixel 8", "17", "Magnet, 432x432", "Done"),
    )
}
