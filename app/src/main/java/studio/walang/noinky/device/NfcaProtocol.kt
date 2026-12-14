package studio.walang.noinky.device

/**
 * Wire protocol for NFC-powered e-paper driven by raw NfcA frames starting CD.
 * Pure logic only: no Android types, so it runs in JVM unit tests. Transport is in [NfcaTag].
 */
object NfcaProtocol {

    // Palette indices: 0 black, 1 white, 2 red.
    private const val BLACK = 0
    private const val RED = 2

    /** [cols] x [rows] is the panel's own scan order; [rotated] panels are shown to the user in landscape. */
    class Panel(
        val label: String,
        val id: Int,
        val cols: Int,
        val rows: Int,
        val chunk: Int,
        val rotated: Boolean = false,
        val red: Boolean = false,
        /** False when the panel's replies to image data aren't a usable OK; it still replies. */
        val acksData: Boolean = true,
    ) {
        val width get() = if (rotated) rows else cols
        val height get() = if (rotated) cols else rows
    }

    /** The 1.54" keychain has no shared base board: its own UID, upload commands and status command. */
    const val ID_1IN54B = 0
    private const val ID_2IN7 = 16

    val PANELS = listOf(
        Panel("1.54\" black/white/red", ID_1IN54B, 200, 200, 100, red = true),
        Panel("2.13\"", 4, 122, 250, 16, rotated = true),
        Panel("2.13\" black/white/red", 5, 104, 212, 106, rotated = true, red = true, acksData = false),
        Panel("2.7\"", ID_2IN7, 176, 264, 121, rotated = true),
        Panel("2.9\"", 7, 128, 296, 16, rotated = true),
        Panel("4.2\"", 10, 400, 300, 100),
        Panel("7.5\"", 14, 800, 480, 120),
    )

    val POWER_OFF = cmd(0x04)

    fun status(p: Panel) = if (p.id == ID_1IN54B) cmd(0x08) else cmd(0x0A)

    /** The UID tells the 1.54" from the rest, but the other sizes all share one UID. */
    fun matches(p: Panel, uid: ByteArray): Boolean {
        val s = String(uid, Charsets.ISO_8859_1)
        return if (p.id == ID_1IN54B) s == "FSTN10m" || s == "FSTN11m" else s == "WSDZ10m"
    }

    fun isOk(resp: ByteArray) = resp.size >= 2 && resp[0] == 0.toByte() && resp[1] == 0.toByte()
    fun isIdle(resp: ByteArray) = resp.size >= 2 && resp[0] == 0xFF.toByte() && resp[1] == 0.toByte()

    /** Commands that wake and configure the panel. They need a pause between them. */
    fun setup(p: Panel): List<ByteArray> =
        if (p.id == ID_1IN54B) listOf(cmd(0x0D), cmd(0x00), cmd(0x01), cmd(0x02), cmd(0x03))
        else listOf(cmd(0x0D), cmd(0x00, p.id), cmd(0x01), cmd(0x02), cmd(0x03), cmd(0x05), cmd(0x06), cmd(0x07, 0))

    /** Image upload, ending with the command that starts the redraw. */
    fun upload(p: Panel, idx: ByteArray): List<ByteArray> {
        require(idx.size == p.width * p.height)
        val black = plane(p, idx, BLACK)
        val blank = ByteArray(black.size) { -1 }
        return when {
            p.id == ID_1IN54B -> {
                val red = plane(p, idx, RED)
                for (i in red.indices) red[i] = (red[i].toInt() xor 0xFF).toByte()
                data(0x05, p, black) + cmd(0x04) + data(0x05, p, red) + cmd(0x06)
            }
            // Shows the second buffer; skipping the blank first one turns the panel black.
            p.id == ID_2IN7 -> data(0x08, p, blank) + cmd(0x18) + data(0x19, p, black) + cmd(0x09)
            p.red -> data(0x08, p, black) + cmd(0x18) + data(0x19, p, plane(p, idx, RED)) + cmd(0x09)
            else -> data(0x08, p, black) + cmd(0x18) + cmd(0x09)
        }
    }

    fun isData(frame: ByteArray) = frame.size > 3

    /** One bit per pixel in scan order, MSB first, rows padded to whole bytes: 0 where the pixel is [ink], else 1. */
    fun plane(p: Panel, idx: ByteArray, ink: Int): ByteArray {
        val stride = (p.cols + 7) / 8
        val out = ByteArray(stride * p.rows) { -1 }
        for (y in 0 until p.rows) for (x in 0 until p.cols) {
            val src = if (p.rotated) x * p.width + (p.width - 1 - y) else y * p.width + x
            if (idx[src].toInt() != ink) continue
            val i = y * stride + x / 8
            out[i] = (out[i].toInt() and (0x80 shr (x % 8)).inv()).toByte()
        }
        return out
    }

    private fun data(op: Int, p: Panel, plane: ByteArray): List<ByteArray> =
        (plane.indices step p.chunk).map { cmd(op, p.chunk) + plane.copyOfRange(it, it + p.chunk) }

    private fun cmd(vararg b: Int) = byteArrayOf(0xCD.toByte()) + ByteArray(b.size) { b[it].toByte() }
}
