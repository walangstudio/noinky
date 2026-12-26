package studio.walang.noinky

/** What the Help screen says. Plain text, no Android types, so it can be tested on the JVM. */
internal class Tip(val title: String, val body: String)

internal val TIPS = listOf(
    Tip(
        "Before you start",
        "Take off the phone's case. Take the tag off the fridge or any other metal, which blocks NFC. " +
            "Keep bank cards and other NFC cards away: the phone may find a card instead of your tag.",
    ),
    Tip(
        "Find the spot first",
        "With InkTap open, slide the tag slowly over the back of the phone until it buzzes and the status says Tag found. " +
            "Remember that spot. If you can't find it, turn the tag upside down and try again.",
    ),
    Tip(
        "Keep still while it draws",
        "Sending the photo takes about 15 seconds on a large magnet, and drawing it about 20 more. The picture may flash or look finished early: " +
            "wait for Done. Try resting the phone face down on a table with the tag on top.",
    ),
    Tip(
        "It says Needs more power",
        "The photo is on the tag, but the tag isn't getting enough power to draw it. Lift the tag off, wait two seconds and put it back, " +
            "moving it a few millimetres if that doesn't help. InkTap tries again by itself and doesn't send the photo again.",
    ),
    Tip(
        "The picture is half drawn, or two pictures are mixed",
        "The tag lost power partway through. Nothing is broken: send the photo again, and a redraw that finishes clears it.",
    ),
    Tip(
        "The phone stops finding the tag",
        "Turn NFC off and on in the phone's settings, or close InkTap and open it again. The phone's NFC can stop after several failed tries.",
    ),
    Tip(
        "It still doesn't work",
        "Some phones give a tag less power than others, and large screens need the most. Try another phone if you can.",
    ),
)

/** Results from real tests on a 432x432 magnet, by Build.MODEL. Keep in step with COMPATIBILITY.md. */
private val PHONES = mapOf(
    "Pixel 8" to "Tested: this phone can draw a large 4-colour magnet. It may take a few tries to find the spot.",
    "NE2215" to "Tested: this phone finds a large 4-colour magnet and sends the photo, but hasn't managed to draw it yet. Another phone may work better.",
)

internal fun phoneNote(model: String) =
    PHONES[model] ?: "Nobody has reported a test on this phone yet. Tell us how it goes, whether it works or not."

/** Pasted into a bug report by the user; nothing here identifies them. */
internal fun report(app: String, maker: String, model: String, android: String, screen: String, status: String) =
    "InkTap $app\nPhone: $maker $model\nAndroid: $android\nScreen: $screen\nLast message: $status"
