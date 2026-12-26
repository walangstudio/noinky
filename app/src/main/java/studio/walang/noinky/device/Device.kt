package studio.walang.noinky.device

import android.nfc.Tag
import java.io.IOException

/**
 * One kind of NFC e-paper tag. To support another, implement this and add it to [DEVICES].
 * The app renders the photo at [width]x[height] as indices into [palette], then calls [write].
 */
interface Device {
    /** Saved to remember the user's choice: never change it. */
    val id: String
    val name: String
    val width: Int
    val height: Int
    /** RGB colours the panel shows; tune if previews and the panel disagree. */
    val palette: IntArray

    /**
     * Uploads [image] and waits for the redraw. Runs on the NFC thread; reports 0..100 through
     * [progress] and anything the user should do through [status] (heading, body), which also buzzes the phone.
     */
    @Throws(IOException::class)
    fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit, status: (String, String) -> Unit)
}

/** A failure the user can act on; the message is shown as is. */
open class DeviceError(message: String) : IOException(message)

val DEVICES: List<Device> = listOf(BwryKeychain) + NfcaProtocol.PANELS.map(::NfcaTag)

/**
 * The photo is on the tag, and the next step needs the tag switched off and on again: the app turns the NFC field off
 * for a moment and calls write again. [heading] and [body] are shown meanwhile.
 */
class NeedsRestart(val heading: String, val body: String) : IOException(heading)

/** The panel reported a size other than the one the image was rendered for. Nothing was written. */
class FrameDetected(val width: Int, val height: Int) :
    DeviceError("Found a ${width}x$height screen. Check the crop, then press Ready to send again.")

/** The panel answered, but in a layout this app doesn't know. Nothing was written; [details] helps add support. */
class UnsupportedScreen(val details: String) :
    DeviceError("This screen isn't supported yet. Nothing was written. Its details were copied so you can report them.")
