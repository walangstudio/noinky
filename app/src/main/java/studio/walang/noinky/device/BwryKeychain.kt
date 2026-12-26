package studio.walang.noinky.device

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.util.Log
import java.io.IOException
import kotlin.concurrent.thread

/**
 * 4-colour battery-less NFC e-paper over IsoDep (Einky keychains and photo frames, and similar panels).
 * The panel reports its size, so this driver takes any 4-colour size: until a panel has been read,
 * [width] and [height] hold the last size seen (200x200, the keychain, at first).
 */
object BwryKeychain : Device {
    override val id = "bwry-200" // kept from the keychain-only driver so saved choices still match
    override val name = "4-colour NFC frame or keychain (size detected)"
    @Volatile override var width = 200
    @Volatile override var height = 200
    override val palette = BwryProtocol.PALETTE

    override fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit, status: (String, String) -> Unit) {
        val iso = IsoDep.get(tag) ?: throw DeviceError("This tag is not a supported 4-colour e-paper screen.")
        try {
            iso.connect()
            iso.timeout = 5000
            val cfg = readConfig(iso)
            // The photo was cropped for another size: don't write, let the user re-crop for this panel.
            if (cfg.width * cfg.height != image.size || cfg.width != width || cfg.height != height) throw FrameDetected(cfg.width, cfg.height)
            val keychain = cfg.width == 200 && cfg.height == 200
            val photo = stored?.takeIf { it.uid.contentEquals(tag.id) && it.image.contentEquals(image) }
            if (photo == null) {
                stored = null
                upload(iso, cfg, image, progress)
                if (!keychain) {
                    stored = Stored(tag.id, image)
                    Thread.sleep(500)
                    throw NeedsRestart("Photo sent - don't move", "Keep holding. The tag draws it next.")
                }
                waitIdle(iso)
            } else Log.d("InkTap", "photo already on the tag")
            iso.timeout = REDRAW_MAX_MS
            // The polled redraw is the one proven on the keychain; bigger panels need to say why a redraw failed.
            if (photo == null) refresh(iso, progress) else heldRefresh(iso, photo, progress, status)
            stored = null
            progress(100)
        } finally {
            runCatching { iso.close() }
        }
    }

    /** A photo that is on the tag but not drawn yet, so a tag lost mid-redraw needs only the redraw again. NFC thread only. */
    private class Stored(val uid: ByteArray, val image: ByteArray) {
        var tries = 0
    }
    private var stored: Stored? = null

    private fun upload(iso: IsoDep, cfg: BwryProtocol.Config, image: ByteArray, progress: (Int) -> Unit) {
        val data = BwryProtocol.pack(cfg, image)
        val per = data.size / cfg.sections
        val apdus = (0 until cfg.sections).flatMap { s -> BwryProtocol.sectionApdus(s, data.copyOfRange(s * per, (s + 1) * per)) }
        apdus.forEachIndexed { i, apdu ->
            val r = send(iso, apdu)
            if (!BwryProtocol.isOk(r)) throw DeviceError("The screen rejected the data (${r.hex()}). Try again.")
            progress(UPLOAD_SHARE * (i + 1) / apdus.size)
        }
    }

    private fun readConfig(iso: IsoDep): BwryProtocol.Config {
        var info = send(iso, BwryProtocol.CMD_CONFIG.unhex())
        val mode = send(iso, BwryProtocol.CMD_MODE.unhex())
        // Some cards answer 00D1 only after the auth command. That command is a standard PIN check, which a bank card
        // could count as a wrong PIN, so send it only to a tag that has answered an e-paper command.
        if (!BwryProtocol.isOk(info) && BwryProtocol.isOk(mode)) {
            send(iso, BwryProtocol.CMD_AUTH.unhex())
            info = send(iso, BwryProtocol.CMD_CONFIG.unhex())
        }
        return BwryProtocol.parseConfig(info, mode)
            ?: throw UnsupportedScreen("info=${info.hex()} mode=${mode.hex()}")
    }

    /**
     * The tag answers only when the redraw is over. A 432x432 magnet only ever finished one that was the first command
     * after power-up: right after an upload, or repeated on the same contact, it raised its low power alarm or dropped off.
     */
    private fun heldRefresh(iso: IsoDep, photo: Stored, progress: (Int) -> Unit, status: (String, String) -> Unit) {
        val delay = CHARGE_DELAYS[photo.tries++ % CHARGE_DELAYS.size]
        val start = System.currentTimeMillis()
        val ticker = thread {
            runCatching {
                // The alarm comes about a second after power-up, so past that the panel is drawing.
                Thread.sleep(delay * 100L + 2500)
                status("Drawing - don't move", "The picture may flash. Keep holding until it says Done.")
                val drawing = System.currentTimeMillis()
                while (true) {
                    progress(redrawProgress(System.currentTimeMillis() - drawing))
                    Thread.sleep(250)
                }
            }
        }
        val r = try {
            send(iso, BwryProtocol.refreshApdu(0, withFlag = false, delay = delay)).hex()
        } catch (e: IOException) {
            "lost"
        } finally {
            ticker.interrupt()
            ticker.join()
        }
        val took = System.currentTimeMillis() - start
        Log.d("InkTap", "redraw ${photo.tries} with delay $delay: $r after $took ms")
        when {
            // No panel redraws this fast: it answered without waiting, so ask until it is done.
            r.endsWith("9000") -> if (took < 3000) pollRedraw(iso, progress)
            r != "lost" && r != BwryProtocol.LOW_POWER -> throw IOException("redraw refused ($r)")
            photo.tries % MAX_TRIES == 0 -> throw DeviceError("The photo is on the tag, but the phone isn't giving it enough power to draw it. Take off any case, find a better spot and press Ready to send. Help has more tips.")
            photo.tries < 3 -> throw NeedsRestart("Trying again - don't move", "Your photo is on the tag. It didn't draw yet.")
            else -> throw NeedsRestart("Needs more power", "Your photo is on the tag. Lift it off, wait two seconds, and put it back a few millimetres over. It tries again by itself.")
        }
    }

    // Start the redraw, then poll status: the steady traffic keeps the battery-less panel powered.
    // 019000 = redrawing, 009000 = idle/done.
    private fun refresh(iso: IsoDep, progress: (Int) -> Unit) {
        val r = send(iso, BwryProtocol.refreshApdu(0, withFlag = true)).hex()
        if (!r.endsWith("9000")) throw IOException("refresh refused ($r)")
        pollRedraw(iso, progress, started = r == "019000")
    }

    private fun pollRedraw(iso: IsoDep, progress: (Int) -> Unit, started: Boolean = false) {
        val start = System.currentTimeMillis()
        var started = started
        while (System.currentTimeMillis() - start < 60_000) {
            Thread.sleep(100)
            val elapsed = System.currentTimeMillis() - start
            progress(redrawProgress(elapsed))
            when (val s = send(iso, BwryProtocol.STATUS.unhex()).hex()) {
                "019000" -> started = true
                "009000" -> if (started || System.currentTimeMillis() - start > 3000) return
                else -> throw IOException("refresh status $s")
            }
        }
        throw IOException("refresh timed out")
    }

    private fun redrawProgress(elapsed: Long) = minOf(99, UPLOAD_SHARE + ((100 - UPLOAD_SHARE) * elapsed / REDRAW_MS).toInt())

    // The keychain drops off the field if refresh arrives while it is still storing a large upload. Give up waiting after
    // a few seconds and redraw anyway: a 432x432 magnet says 019000 for as long as its photo isn't drawn.
    private fun waitIdle(iso: IsoDep) {
        repeat(50) {
            if (send(iso, BwryProtocol.STATUS.unhex()).hex() != "019000") return
            Thread.sleep(100)
        }
    }

    private fun send(iso: IsoDep, apdu: ByteArray): ByteArray {
        val r = iso.transceive(apdu)
        Log.d("InkTap", "> ${apdu.hex().take(40)}  < ${r.hex()}")
        return r
    }

    // Progress bar split: upload is quick, the ~17 s redraw dominates.
    private const val UPLOAD_SHARE = 30
    private const val REDRAW_MAX_MS = 60_000
    private const val MAX_TRIES = 12
    private val CHARGE_DELAYS = intArrayOf(20, 40, 10, 5) // 2 s first: the delay a 432x432 magnet first finished with
    private const val REDRAW_MS = 18_000L
}
