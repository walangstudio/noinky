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

    /** Uploads [image] and waits for the redraw. Runs on the NFC thread; reports 0..100 through [progress]. */
    @Throws(IOException::class)
    fun write(tag: Tag, image: ByteArray, progress: (Int) -> Unit)
}

/** A failure the user can act on; the message is shown as is. */
class DeviceError(message: String) : IOException(message)

val DEVICES: List<Device> = listOf(BwryKeychain) + NfcaProtocol.PANELS.map(::NfcaTag)
