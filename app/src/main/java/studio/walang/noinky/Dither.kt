package studio.walang.noinky

/** Floyd-Steinberg dither of ARGB pixels to indices into [palette] (RGB). A grey-only palette matches brightness, not hue. */
fun quantize(argb: IntArray, w: Int, h: Int, palette: IntArray, diffuse: Boolean = true): ByteArray {
    val err = Array(3) { FloatArray(w * h) }
    for (i in argb.indices) {
        err[0][i] = (argb[i] shr 16 and 0xFF).toFloat()
        err[1][i] = (argb[i] shr 8 and 0xFF).toFloat()
        err[2][i] = (argb[i] and 0xFF).toFloat()
    }
    if (palette.all { it and 0xFF == it shr 8 and 0xFF && it and 0xFF == it shr 16 and 0xFF }) {
        for (i in argb.indices) {
            val luma = 0.299f * err[0][i] + 0.587f * err[1][i] + 0.114f * err[2][i]
            for (ch in 0..2) err[ch][i] = luma
        }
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

/**
 * Lightens (level above 50) or darkens (below 50) the mid-tones of ARGB pixels in place, leaving pure black
 * and white alone. E-paper prints darker than a phone screen, so photos often need their shadows opened up.
 */
fun midtones(argb: IntArray, level: Int): IntArray {
    if (level == 50) return argb
    val gamma = Math.pow(2.0, (50 - level.coerceIn(0, 100)) / 50.0) // 0.5 (lighter) .. 2.0 (darker)
    val lut = IntArray(256) { (255 * Math.pow(it / 255.0, gamma) + 0.5).toInt().coerceIn(0, 255) }
    for (i in argb.indices) {
        val p = argb[i]
        argb[i] = (p and 0xFF000000.toInt()) or (lut[p shr 16 and 0xFF] shl 16) or (lut[p shr 8 and 0xFF] shl 8) or lut[p and 0xFF]
    }
    return argb
}

/**
 * Display colours for a palette's inks: e-paper white is a warm grey and its black isn't jet black,
 * so the preview uses these instead of the pure values the dither matches against.
 */
fun paperInks(palette: IntArray): IntArray = IntArray(palette.size) {
    when (palette[it]) {
        0xFFFFFF -> 0xE9E6DC
        0x000000 -> 0x26262A
        else -> palette[it]
    }
}
