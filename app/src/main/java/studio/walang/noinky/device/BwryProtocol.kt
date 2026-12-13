package studio.walang.noinky.device

/**
 * Wire protocol for 4-colour (black/white/red/yellow) battery-less NFC e-paper keychains.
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
        val width: Int,
        val height: Int,
        val flipH: Boolean,
        val flipV: Boolean,
        val hasPower: Boolean,
        // Section = image slot on the tag (B1 imageCount); slot 0 is the one displayed. Verified on hardware.
        val sections: Int = 1,
    )

    /**
     * Parses the 00D1 response. Only the 4-colour layout is supported; anything else returns null
     * rather than guessing a layout and writing garbage.
     */
    fun parseConfig(info: ByteArray, mode: ByteArray): Config? {
        if (info.size < 9 || info[0] != 0xA0.toByte()) return null
        val old4 = mode.hex().contains(OLD_4COLOR)
        val colorCode = info[4].u()
        if (!old4 || colorCode != 0x20) return null
        val height = (info[5].u() shl 8) or info[6].u()
        val width = (info[7].u() shl 8) or info[8].u()
        val tags = tlv(info)
        return Config(
            width = width,
            height = height / 2,
            flipH = info[3].u() and 0x80 != 0,
            flipV = info[3].u() and 0x40 != 0,
            hasPower = tags[0xB3]?.firstOrNull()?.u() == 1,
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

    /** Packs palette indices (row-major, width*height) into the panel's 2-bit layout. */
    fun pack(cfg: Config, idx: ByteArray): ByteArray {
        val w = cfg.width
        val h = cfg.height
        require(idx.size == w * h)
        val out = ByteArray(w * h / 4)
        var n = 0
        var acc = 0
        for (row in 0 until h) for (col in 0 until w) {
            val sx = if (cfg.flipH) col else w - 1 - col
            val sy = if (cfg.flipV) h - 1 - row else row
            val slot = col and 3
            if (slot == 0) acc = 0
            acc = acc or (CODE[idx[sy * w + sx].toInt()] shl (6 - 2 * slot))
            if (slot == 3) out[n++] = acc.toByte()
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

    fun refreshApdu(section: Int, withFlag: Boolean): ByteArray =
        byteArrayOf(0xF0.toByte(), 0xD4.toByte(), 0x85.toByte(), (if (withFlag) section or 0x80 else section).toByte(), 0)

    fun isOk(resp: ByteArray) = resp.size >= 2 && resp[resp.size - 2] == 0x90.toByte() && resp[resp.size - 1] == 0.toByte()

    private fun Byte.u() = toInt() and 0xFF
}

fun ByteArray.hex() = joinToString("") { "%02X".format(it) }
fun String.unhex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
