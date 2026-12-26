package studio.walang.noinky.device

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.NfcA
import android.util.Log

/** NFC-powered e-paper driven by raw NfcA frames. Not yet tested on real hardware. */
class NfcaTag(private val panel: NfcaProtocol.Panel) : Device {
    override val id = "nfca-${panel.id}"
    override val name = "${panel.label} e-paper (experimental)"
    override val width = panel.width
    override val height = panel.height
    override val palette = if (panel.red) intArrayOf(0x000000, 0xFFFFFF, 0xC81E1E) else intArrayOf(0x000000, 0xFFFFFF)

    override fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit, status: (String, String) -> Unit) {
        if (!NfcaProtocol.matches(panel, tag.id)) throw DeviceError(
            if (IsoDep.get(tag) != null) "This tag isn't a ${panel.label} screen, or it's a newer revision that isn't supported yet. Check the selected screen. Nothing was written."
            else "This tag isn't a ${panel.label} screen. Check the selected screen. Nothing was written."
        )
        val nfc = NfcA.get(tag) ?: throw DeviceError("This tag isn't a supported screen.")
        // Built before connecting: the tag must not sit in silence while a large image is packed.
        val frames = NfcaProtocol.upload(panel, image)
        try {
            nfc.connect()
            nfc.timeout = 2000
            for (c in NfcaProtocol.setup(panel)) {
                command(nfc, c)
                Thread.sleep(PAUSE_MS)
            }
            frames.forEachIndexed { i, f ->
                // Data chunks carry no offset, so a resent chunk would be stored twice: send once.
                if (!NfcaProtocol.isData(f)) command(nfc, f)
                else nfc.transceive(f).let { r -> if (panel.acksData && !NfcaProtocol.isOk(r)) refused(f, r) }
                progress(UPLOAD_SHARE * (i + 1) / frames.size)
            }
            waitRedraw(nfc, progress)
            // The picture is already up, so a tag lifted now is still a success.
            runCatching { nfc.transceive(NfcaProtocol.POWER_OFF) }
            progress(100)
        } finally {
            runCatching { nfc.close() }
        }
    }

    private fun command(nfc: NfcA, frame: ByteArray) {
        var r = ByteArray(0)
        repeat(RETRIES) {
            r = nfc.transceive(frame)
            if (NfcaProtocol.isOk(r)) return
            Thread.sleep(RETRY_MS)
        }
        refused(frame, r)
    }

    private fun refused(frame: ByteArray, r: ByteArray): Nothing {
        Log.w("Noinky", "refused ${frame.hex().take(12)} < ${r.hex()}")
        throw DeviceError("The screen refused the data (${r.hex()}). Try again.")
    }

    // Short gaps only: after ~125 ms of silence Android sends its own presence check, which the tag may not answer.
    private fun waitRedraw(nfc: NfcA, progress: (Int) -> Unit) {
        val start = System.currentTimeMillis()
        var started = false
        while (true) {
            Thread.sleep(PAUSE_MS)
            val idle = NfcaProtocol.isIdle(nfc.transceive(NfcaProtocol.status(panel)))
            val elapsed = System.currentTimeMillis() - start
            // An idle reply right after the refresh command can mean the redraw hasn't begun.
            if (idle && (started || elapsed > 3000)) return
            if (!idle) started = true
            if (elapsed > 40_000) throw DeviceError("The screen didn't report finishing its redraw. If the photo isn't showing, try again.")
            progress(minOf(99, UPLOAD_SHARE + ((100 - UPLOAD_SHARE) * elapsed / (if (panel.red) 15_000 else 6_000)).toInt()))
        }
    }

    private companion object {
        const val PAUSE_MS = 100L
        const val RETRIES = 10
        const val RETRY_MS = 50L
        const val UPLOAD_SHARE = 60
    }
}
