package studio.walang.noinky

/** Floyd-Steinberg dither of ARGB pixels to indices into [palette] (RGB). */
fun quantize(argb: IntArray, w: Int, h: Int, palette: IntArray, diffuse: Boolean = true): ByteArray {
    val err = Array(3) { FloatArray(w * h) }
    for (i in argb.indices) {
        err[0][i] = (argb[i] shr 16 and 0xFF).toFloat()
        err[1][i] = (argb[i] shr 8 and 0xFF).toFloat()
        err[2][i] = (argb[i] and 0xFF).toFloat()
    }
    val out = ByteArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        // Unclamped error snowballs into speckle: red/yellow inks don't span the RGB cube.
        for (ch in 0..2) err[ch][i] = err[ch][i].coerceIn(0f, 255f)
        var best = 0
        var bestD = Float.MAX_VALUE
        for (p in palette.indices) {
            val c = palette[p]
            val dr = err[0][i] - (c shr 16 and 0xFF)
            val dg = err[1][i] - (c shr 8 and 0xFF)
            val db = err[2][i] - (c and 0xFF)
            val d = dr * dr + dg * dg + db * db
            if (d < bestD) { bestD = d; best = p }
        }
        out[i] = best.toByte()
        if (!diffuse) continue
        for (ch in 0..2) {
            val e = err[ch][i] - (palette[best] shr (16 - 8 * ch) and 0xFF)
            if (x + 1 < w) err[ch][i + 1] += e * 7 / 16
            if (y + 1 < h) {
                if (x > 0) err[ch][i + w - 1] += e * 3 / 16
                err[ch][i + w] += e * 5 / 16
                if (x + 1 < w) err[ch][i + w + 1] += e / 16
            }
        }
    }
    return out
}
