package studio.walang.noinky.device

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.util.Log
import java.io.IOException

/** 200x200 4-colour battery-less keychain over IsoDep. */
object BwryKeychain : Device {
    override val id = "bwry-200"
    override val name = "4-colour keychain"
    override val width = 200
    override val height = 200
    override val palette = BwryProtocol.PALETTE

    override fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit) {
        val iso = IsoDep.get(tag) ?: throw DeviceError("This tag is not a supported e-paper keychain.")
        try {
            iso.connect()
            iso.timeout = 5000
            val cfg = BwryProtocol.parseConfig(send(iso, BwryProtocol.CMD_CONFIG.unhex()), send(iso, BwryProtocol.CMD_MODE.unhex()))
                ?: throw DeviceError("Unsupported keychain layout. Nothing was written.")
            if (cfg.width * cfg.height != image.size) throw DeviceError("Unexpected screen size ${cfg.width}x${cfg.height}. Nothing was written.")
            val data = BwryProtocol.pack(cfg, image)
            val per = data.size / cfg.sections
            val apdus = (0 until cfg.sections).flatMap { s -> BwryProtocol.sectionApdus(s, data.copyOfRange(s * per, (s + 1) * per)) }
            apdus.forEachIndexed { i, apdu ->
                val r = send(iso, apdu)
                if (!BwryProtocol.isOk(r)) throw DeviceError("Keychain rejected the data (${r.hex()}). Try again.")
                progress(UPLOAD_SHARE * (i + 1) / apdus.size)
            }
            iso.timeout = 50000
            waitIdle(iso)
            refresh(iso, progress)
            progress(100)
        } finally {
            runCatching { iso.close() }
        }
    }

    // Start the redraw, then poll status: the steady traffic keeps the battery-less panel powered.
    // 019000 = redrawing, 009000 = idle/done.
    private fun refresh(iso: IsoDep, progress: (Int) -> Unit) {
        val r = send(iso, BwryProtocol.refreshApdu(0, withFlag = true)).hex()
        if (r != "9000" && r != "009000" && r != "019000") throw IOException("refresh refused ($r)")
        val start = System.currentTimeMillis()
        var started = r == "019000"
        while (System.currentTimeMillis() - start < 60_000) {
            Thread.sleep(100)
            val elapsed = System.currentTimeMillis() - start
            progress(minOf(99, UPLOAD_SHARE + ((100 - UPLOAD_SHARE) * elapsed / REDRAW_MS).toInt()))
            when (val s = send(iso, BwryProtocol.STATUS.unhex()).hex()) {
                "019000" -> started = true
                "009000" -> if (started || System.currentTimeMillis() - start > 3000) return
                else -> throw IOException("refresh status $s")
            }
        }
        throw IOException("refresh timed out")
    }

    // The tag drops off the field if refresh arrives while it is still storing a large upload.
    private fun waitIdle(iso: IsoDep) {
        repeat(50) {
            if (send(iso, BwryProtocol.STATUS.unhex()).hex() != "019000") return
            Thread.sleep(100)
        }
    }

    private fun send(iso: IsoDep, apdu: ByteArray): ByteArray {
        val r = iso.transceive(apdu)
        Log.d("Noinky", "> ${apdu.hex().take(40)}  < ${r.hex()}")
        return r
    }

    // Progress bar split: upload is quick, the ~17 s redraw dominates.
    private const val UPLOAD_SHARE = 30
    private const val REDRAW_MS = 18_000L
}
