package studio.walang.noinky.device

/**
 * Wire protocol for 4-colour (black/white/red/yellow) battery-less NFC e-paper: Einky keychains and frames,
 * and Good Display style 4-colour cards. The panel reports its own size.
 * Pure logic only: no Android types, so it runs in JVM unit tests. Transport is in [BwryKeychain].
 */
object BwryProtocol {

    // Palette order is the dither output index; codes are what the panel expects.
    // Panel inks, not pure RGB: matching photos against pure red/yellow sends most mid-tones to black.
    // Calibration knob - tune if previews and the panel disagree.
    val PALETTE = intArrayOf(0x000000, 0xFFFFFF, 0xC81E1E, 0xF0C800)
    private val CODE = intArrayOf(0, 1, 3, 2)

    const val CMD_CONFIG = "00D1000000"
    const val CMD_MODE = "F0D8000005000000000E"
    const val STATUS = "F0DE000001"
    private const val OLD_4COLOR = "345F636F6C6F722053637265656E"

    data class Config(
        /** Logical image size, as the user sees the panel. */
        val width: Int,
        val height: Int,
        val flipH: Boolean,
        val flipV: Boolean,
        val hasPower: Boolean,
        // Section = image slot on the tag (B1 imageCount); slot 0 is the one displayed. Verified on hardware.
        val sections: Int = 1,
        /** Framebuffer is the logical image turned 90 degrees clockwise (some wide panels). */
        val rotated: Boolean = false,
    )

    /** Colour mode byte (A0[1]) of the 4-colour panels seen so far: Einky keychain and Good Display 4-colour cards. */
    private const val MODE_4COLOR = 0x07
    // Panels whose framebuffer is rotated / row-reversed, from published notes on Good Display cards.
    private val ROTATED = setOf(296 to 128, 250 to 128)
    private val VFLIP = setOf(250 to 128)

    /**
     * Parses the 00D1 response (A0 = flags, colour mode, rows per block, height x bpp, width).
     * Only 4-colour layouts are supported; anything else returns null rather than guessing a
     * layout and writing garbage. The size comes from the panel, so any 4-colour size works.
     */
    fun parseConfig(info: ByteArray, mode: ByteArray): Config? {
        if (info.size < 9 || info[0] != 0xA0.toByte() || info[1].u() < 7) return null
        val old4 = mode.hex().contains(OLD_4COLOR)
        val colorMode = info[3].u()
        if (colorMode != MODE_4COLOR && !old4) return null
        val heightRaw = (info[5].u() shl 8) or info[6].u()
        var width = (info[7].u() shl 8) or info[8].u()
        var height = heightRaw / 2 // 2 bits per pixel
        if (width <= 0 || height <= 0 || width > 2000 || height > 2000) return null
        val tags = tlv(info)
        val hasPower = tags[0xB3]?.firstOrNull()?.u() == 1
        if (colorMode != MODE_4COLOR) {
            // Older 4-colour firmware: orientation bits live in the colour mode byte.
            return Config(width, height, flipH = colorMode and 0x80 != 0, flipV = colorMode and 0x40 != 0, hasPower = hasPower)
        }
        // Some panels report portrait numbers for a landscape screen.
        val swapped = width < height
        if (swapped) width = height.also { height = width }
        val rotated = (width to height) in ROTATED
        return Config(
            width = width,
            height = height,
            flipH = swapped && !rotated,
            flipV = (width to height) in VFLIP,
            hasPower = hasPower,
            rotated = rotated,
        )
    }

    private fun tlv(b: ByteArray): Map<Int, ByteArray> {
        val out = HashMap<Int, ByteArray>()
        var i = 0
        while (i + 1 < b.size) {
            val len = b[i + 1].u()
            if (i + 2 + len > b.size) break
            out[b[i].u()] = b.copyOfRange(i + 2, i + 2 + len)
            i += 2 + len
        }
        return out
    }

    /**
     * Packs palette indices (row-major, width*height) into the panel's 2-bit layout:
     * framebuffer rows (after rotation and flips), each read right-to-left, first pixel of a byte in the high bits.
     */
    fun pack(cfg: Config, idx: ByteArray): ByteArray {
        val w = cfg.width
        val h = cfg.height
        require(idx.size == w * h)
        val fbW = if (cfg.rotated) h else w
        val fbH = if (cfg.rotated) w else h
        val perRow = (fbW + 3) / 4
        val out = ByteArray(perRow * fbH)
        for (row in 0 until fbH) for (col in 0 until perRow * 4) {
            // Rows are padded on the right to whole bytes and read right-to-left; a flipped row is reversed first.
            val v = perRow * 4 - 1 - col
            val fx = if (cfg.flipH) fbW - 1 - v else v
            val fy = if (cfg.flipV) fbH - 1 - row else row
            val code = if (v >= fbW) 0 else {
                // Clockwise rotation: framebuffer (fx, fy) shows logical pixel (fy, h - 1 - fx).
                val (lx, ly) = if (cfg.rotated) fy to (h - 1 - fx) else fx to fy
                CODE[idx[ly * w + lx].toInt()]
            }
            val slot = col and 3
            val n = row * perRow + col / 4
            out[n] = (out[n].toInt() or (code shl (6 - 2 * slot))).toByte()
        }
        return out
    }

    /** A valid LZO1X stream holding the input as one literal run; the panel only decompresses. */
    fun lzoLiteral(src: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(src.size + 16)
        val t = src.size
        require(t >= 4) { "LZO literal run needs at least 4 bytes" }
        when {
            t <= 238 -> out.write(t + 17)
            else -> {
                var rest = t - 18
                out.write(0)
                while (rest > 255) { out.write(0); rest -= 255 }
                out.write(rest)
            }
        }
        out.write(src)
        out.write(byteArrayOf(0x11, 0, 0))
        return out.toByteArray()
    }

    /** Upload APDUs for one section: 2000-byte LZO chunks sent as 250-byte F0D3 frames. */
    fun sectionApdus(section: Int, data: ByteArray): List<ByteArray> {
        val apdus = ArrayList<ByteArray>()
        data.toList().chunked(2000).forEachIndexed { chunk, part ->
            val z = lzoLiteral(part.toByteArray())
            val frames = z.toList().chunked(250)
            frames.forEachIndexed { f, payload ->
                val last = if (f == frames.lastIndex) 1 else 0
                apdus += byteArrayOf(
                    0xF0.toByte(), 0xD3.toByte(), section.toByte(), last.toByte(),
                    (payload.size + 2).toByte(), chunk.toByte(), f.toByte(),
                ) + payload.toByteArray()
            }
        }
        return apdus
    }

    /** The panel's low voltage alarm: the phone isn't feeding the tag enough power to redraw. */
    const val LOW_POWER = "68CA"

    /**
     * Redraw, after giving the panel [delay] x 100 ms to power up (1..127). With the flag the tag answers at once and is
     * polled; without it, it answers when the redraw is over, or says why it failed.
     */
    fun refreshApdu(section: Int, withFlag: Boolean, delay: Int = 5): ByteArray {
        require(delay in 1..127) // 0 means the panel has its own battery
        return byteArrayOf(0xF0.toByte(), 0xD4.toByte(), (0x80 or delay).toByte(), (if (withFlag) section or 0x80 else section).toByte(), 0)
    }

    /** Fallback when 00D1 is refused: some cards want this before anything else. */
    const val CMD_AUTH = "002000010420091210"

    fun isOk(resp: ByteArray) = resp.size >= 2 && resp[resp.size - 2] == 0x90.toByte() && resp[resp.size - 1] == 0.toByte()

    private fun Byte.u() = toInt() and 0xFF
}

fun ByteArray.hex() = joinToString("") { "%02X".format(it) }
fun String.unhex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
