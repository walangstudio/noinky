package studio.walang.noinky

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import studio.walang.noinky.device.DEVICES
import studio.walang.noinky.device.Device
import studio.walang.noinky.device.DeviceError
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

class MainActivity : Activity(), NfcAdapter.ReaderCallback {

    private enum class State { EMPTY, EDITING, ARMED, WRITING }

    /** An image and the screen it was rendered for, so a write can't mix two screens. */
    private class Frame(val device: Device, val pixels: ByteArray)

    private var device = DEVICES.first()
    private var nfc: NfcAdapter? = null
    private lateinit var title: TextView
    private lateinit var line: TextView
    private lateinit var bar: ProgressBar
    private lateinit var crop: CropView
    private lateinit var preview: ImageView
    private lateinit var primary: Button
    private lateinit var photoBtn: Button
    private lateinit var deviceBtn: Button
    private lateinit var ditherBtn: Button
    private lateinit var editTools: List<View>
    private val sliders = mutableListOf<SeekBar>()
    private val levels = DEFAULTS.copyOf()
    private var diffuse = true
    private var photo: Uri? = null
    private var quiet = false
    /** Shared by the UI thread and the NFC thread; ARMED to WRITING and Cancel race, so both use compareAndSet. */
    private val state = AtomicReference(State.EMPTY)
    /** What the tag will show, rendered on the UI thread from the editor. */
    @Volatile private var frame: Frame? = null
    private val render = Runnable(::renderPreview)

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        nfc = NfcAdapter.getDefaultAdapter(this)
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        @Suppress("DEPRECATION")
        if (!night) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (Build.VERSION.SDK_INT >= 29) window.decorView.isForceDarkAllowed = false

        saved?.let { s ->
            s.getIntArray(KEY_LEVELS)?.copyInto(levels)
            diffuse = s.getBoolean(KEY_DIFFUSE, true)
            @Suppress("DEPRECATION")
            photo = s.getParcelable(KEY_PHOTO)
        }
        val chosen = getPreferences(MODE_PRIVATE).getString(KEY_DEVICE, null)
        device = DEVICES.find { it.id == chosen } ?: DEVICES.first()
        buildUi()
        showDevice()
        applyLevels()
        val uri = photo
        if (uri != null) load(uri)
        else go(State.EMPTY, "Pick a photo", if (nfc == null) "This phone has no NFC, so it can't write to a tag." else "Then crop it and send it to your tag.")
    }

    private fun buildUi() {
        val pad = 16.dp
        title = label(17f, R.color.text).apply { typeface = Typeface.DEFAULT_BOLD; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        line = label(14f, R.color.text2).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(colorOf(R.color.accent))
            progressBackgroundTintList = ColorStateList.valueOf(colorOf(R.color.outline))
            contentDescription = "Writing progress"
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp, 12.dp, 12.dp, 12.dp)
            background = GradientDrawable().apply { cornerRadius = 8.dp.toFloat(); setColor(colorOf(R.color.surface)) }
            addView(title)
            addView(line, wrap().apply { topMargin = 4.dp })
            addView(bar, match().apply { topMargin = 8.dp })
        }

        crop = CropView(this).apply {
            onChange = ::updatePreview
            hint = "Tap to choose a photo"
            setOnClickListener { pick() }
        }
        preview = ImageView(this).apply {
            adjustViewBounds = true
            contentDescription = "Preview of the image as the tag will show it"
        }
        val previewCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label(12f, R.color.text2).apply { text = "Tag preview" })
            addView(preview, match().apply { topMargin = 4.dp })
        }
        val editor = LinearLayout(this).apply {
            addView(crop, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f))
            addView(previewCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f).apply { leftMargin = 12.dp })
        }

        deviceBtn = button("") { pickDevice() }

        photoBtn = button("Photo") { pick() }
        val rotate = button("Rotate") { crop.rotate() }.apply { contentDescription = "Rotate 90 degrees" }
        ditherBtn = button("") { diffuse = !diffuse; showDither(); updatePreview() }
        showDither()
        val tools = LinearLayout(this).apply {
            listOf(photoBtn, rotate, ditherBtn).forEachIndexed { i, b ->
                addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) leftMargin = 8.dp })
            }
        }

        val reset = button("Reset", outlined = false) { resetEdits() }
        val adjustHeader = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label(15f, R.color.text).apply { text = "Adjust"; typeface = Typeface.DEFAULT_BOLD }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(reset)
        }

        primary = button("", filled = true) { onPrimary() }.apply { minHeight = 56.dp; minimumHeight = 56.dp }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(card, match())
            addView(deviceBtn, match().apply { topMargin = 12.dp })
            addView(editor, match().apply { topMargin = 12.dp })
            addView(tools, match().apply { topMargin = 12.dp })
            addView(adjustHeader, match().apply { topMargin = 16.dp })
            listOf("Brightness", "Contrast", "Colour").forEachIndexed { i, name ->
                addView(label(14f, R.color.text2).apply { text = name }, match().apply { topMargin = 4.dp })
                addView(SeekBar(this@MainActivity).also(sliders::add).apply {
                    max = 100
                    progress = levels[i]
                    minimumHeight = 48.dp
                    contentDescription = name
                    progressTintList = ColorStateList.valueOf(colorOf(R.color.accent))
                    thumbTintList = ColorStateList.valueOf(colorOf(R.color.accent))
                    progressBackgroundTintList = ColorStateList.valueOf(colorOf(R.color.outline))
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(b: SeekBar, v: Int, user: Boolean) { levels[i] = v; if (!quiet) applyLevels() }
                        override fun onStartTrackingTouch(b: SeekBar) {}
                        override fun onStopTrackingTouch(b: SeekBar) {}
                    })
                }, match())
            }
            addView(primary, match().apply { topMargin = 16.dp })
        }
        editTools = listOf(rotate, ditherBtn, reset) + sliders
        // targetSdk 35 forces edge-to-edge; keep content clear of the status and nav bars.
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(column) })
    }

    private fun onPrimary() {
        when (state.get()) {
            State.EMPTY -> pick()
            State.EDITING -> arm()
            State.ARMED -> if (state.compareAndSet(State.ARMED, State.EDITING)) show("Cancelled", "Press Ready to send when you want to write.")
            else -> {}
        }
    }

    private fun pick() = startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), PICK)

    private fun pickDevice() {
        AlertDialog.Builder(this)
            .setTitle("Which screen do you have?")
            .setSingleChoiceItems(DEVICES.map { it.name }.toTypedArray(), DEVICES.indexOf(device)) { d, i ->
                d.dismiss()
                select(DEVICES[i])
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun select(d: Device) {
        if (d === device) return
        // Disarm first, or a tag tapped right now gets the old crop stretched to the new shape.
        val disarmed = state.compareAndSet(State.ARMED, State.EDITING)
        if (state.get() == State.WRITING) return Toast.makeText(this, "Can't change the screen while writing", Toast.LENGTH_SHORT).show()
        val reshaped = crop.aspect != d.width / d.height.toFloat()
        device = d
        getPreferences(MODE_PRIVATE).edit().putString(KEY_DEVICE, d.id).apply()
        showDevice()
        // A new shape re-renders once the crop is laid out again.
        if (!reshaped) renderPreview()
        show("Screen changed", "Make sure it matches your tag; a wrong size can't always be detected." + if (disarmed) " Check the crop, then press Ready to send." else "")
    }

    private fun showDevice() {
        deviceBtn.text = "Screen: ${device.name}"
        crop.aspect = device.width / device.height.toFloat()
    }

    private fun arm() {
        val adapter = nfc ?: return go(State.EDITING, "No NFC", "This phone has no NFC, so it can't write to a tag.")
        if (!adapter.isEnabled) return go(State.EDITING, "NFC is off", "Turn on NFC in Settings, then press Ready to send.")
        renderPreview()
        go(State.ARMED, "Ready - hold the tag to the phone", "Place it flat on the back of the phone and keep it still.")
    }

    /** Sets [state] now on the calling thread, then updates the screen on the UI thread. */
    private fun go(s: State, head: String, body: String) {
        state.set(s)
        show(head, body)
    }

    /** Updates the screen for whatever the state is when the UI thread gets to it. */
    private fun show(head: String, body: String) {
        runOnUiThread {
            val s = state.get()
            // Screen-off stops NFC, which cuts power to the battery-less panel mid-redraw.
            if (s == State.ARMED || s == State.WRITING) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            title.text = head
            line.text = body
            bar.visibility = if (s == State.WRITING) View.VISIBLE else View.GONE
            primary.text = when (s) {
                State.EMPTY -> "Choose photo"
                State.EDITING -> "Ready to send"
                State.ARMED -> "Cancel"
                State.WRITING -> "Writing…"
            }
            primary.isEnabled = s != State.WRITING
            deviceBtn.isEnabled = s != State.WRITING
            photoBtn.isEnabled = s != State.WRITING
            crop.isEnabled = s != State.WRITING
            val editable = crop.bitmap != null && s != State.WRITING
            editTools.forEach { it.isEnabled = editable }
        }
    }

    @Deprecated("Activity result API needs AndroidX; this app has no dependencies.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == PICK && resultCode == RESULT_OK && uri != null) load(uri)
    }

    private fun load(uri: Uri) {
        val fallback = if (crop.bitmap == null) State.EMPTY else State.EDITING
        try {
            crop.bitmap = decode(uri)
            photo = uri
            go(State.EDITING, "Editing", "Drag and pinch to crop. The preview is what the tag will show.")
        } catch (e: OutOfMemoryError) {
            go(fallback, "Photo too large", "Try a smaller photo.")
        } catch (e: Exception) {
            // Includes SecurityException when a restored Uri lost its read grant after process death.
            Log.w(TAG, "decode failed", e)
            if (fallback == State.EMPTY) photo = null
            go(fallback, "Couldn't open that photo", "Pick another one.")
        }
    }

    // Downsampled so a 50 MP photo fits in memory and under the Canvas bitmap size limit.
    private fun decode(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
            }
        }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
        o.inSampleSize = sampleSize(o.outWidth, o.outHeight)
        o.inJustDecodeBounds = false
        return contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
            ?: throw IOException("unsupported image")
    }

    private fun sampleSize(w: Int, h: Int) = maxOf(1, (maxOf(w, h) + MAX_SIDE - 1) / MAX_SIDE)

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putParcelable(KEY_PHOTO, photo)
        out.putIntArray(KEY_LEVELS, levels)
        out.putBoolean(KEY_DIFFUSE, diffuse)
    }

    // Reader mode stays on while the app is open so a tapped tag comes here, not to the
    // system "New tag collected" screen. Cost: no tap-to-pay while Noinky is in front.
    override fun onResume() {
        super.onResume()
        val adapter = nfc ?: return
        if (!adapter.isEnabled) {
            if (state.compareAndSet(State.ARMED, State.EDITING)) show("NFC is off", "Turn on NFC in Settings, then press Ready to send.")
            return
        }
        adapter.enableReaderMode(this, this, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null)
    }

    override fun onPause() {
        super.onPause()
        nfc?.disableReaderMode(this)
    }

    override fun onTagDiscovered(tag: Tag) {
        val img = frame
        if (img == null || !state.compareAndSet(State.ARMED, State.WRITING)) {
            when (state.get()) {
                State.EMPTY -> show("Not ready yet", "Choose a photo first.")
                State.EDITING -> show("Not ready yet", "Press Ready to send, then hold the tag to the phone.")
                else -> {}
            }
            return
        }
        show("Writing - don't move", "Keep holding until it says Done.")
        runOnUiThread { bar.progress = 0 }
        try {
            img.device.write(tag, img.pixels) { p -> runOnUiThread { bar.progress = p } }
            go(State.EDITING, "Done", "The tag shows your photo. You can move it now.")
        } catch (e: DeviceError) {
            go(State.EDITING, "Couldn't write", e.message!!)
        } catch (e: Throwable) {
            // IOException when the tag leaves the field, SecurityException "Tag is out of date"; Throwable so nothing leaves the UI stuck in WRITING.
            Log.w(TAG, "write failed", e)
            go(State.ARMED, "Lost the tag", "Hold it flat and still on the back of the phone to try again.")
        }
    }

    private fun resetEdits() {
        quiet = true
        DEFAULTS.forEachIndexed { i, v -> sliders[i].progress = v }
        diffuse = true
        showDither()
        crop.reset()
        quiet = false
        applyLevels()
    }

    private fun showDither() {
        ditherBtn.text = if (diffuse) "Dither: on" else "Dither: off"
        ditherBtn.isSelected = diffuse
    }

    // Large screens take too long to dither on every drag event, so they wait for a short pause.
    // Not while armed: a tag can arrive at any moment and must get what the crop box shows.
    private fun updatePreview() {
        if (quiet) return
        crop.removeCallbacks(render)
        if (device.width * device.height > 60_000 && state.get() != State.ARMED) crop.postDelayed(render, 100) else renderPreview()
    }

    private fun renderPreview() {
        crop.removeCallbacks(render)
        if (crop.bitmap == null || crop.width == 0) return
        val w = device.width
        val h = device.height
        val idx = quantize(crop.render(w, h), w, h, device.palette, diffuse)
        frame = Frame(device, idx)
        val bmp = Bitmap.createBitmap(IntArray(idx.size) { device.palette[idx[it].toInt()] or 0xFF000000.toInt() }, w, h, Bitmap.Config.ARGB_8888)
        // Nearest-neighbour so the dither dots look like the panel, not a blur. Panels wider than the preview
        // (two thirds of the crop box) are averaged down, or the dots turn into stripes.
        val room = crop.width * 2 / 3
        val shown = if (w > room * 3 / 2) Bitmap.createScaledBitmap(bmp, w / 2, h / 2, true) else bmp
        preview.setImageDrawable(BitmapDrawable(resources, shown).apply { isFilterBitmap = w > room })
    }

    private fun applyLevels() {
        val b = (levels[0] - 50) * 2.55f
        val c = 0.5f + levels[1] / 50f * 0.5f
        val t = 127.5f * (1 - c) + b
        crop.colors = ColorMatrix().apply {
            setSaturation(levels[2] / 50f)
            postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        }
    }

    private fun label(sp: Float, colorRes: Int) = TextView(this).apply { textSize = sp; setTextColor(colorOf(colorRes)) }

    private fun button(label: String, filled: Boolean = false, outlined: Boolean = true, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        minHeight = 48.dp
        minimumHeight = 48.dp
        stateListAnimator = null
        val enabled = intArrayOf(android.R.attr.state_enabled)
        val states = arrayOf(enabled, intArrayOf())
        setTextColor(ColorStateList(states, intArrayOf(colorOf(if (filled) R.color.on_accent else R.color.accent), colorOf(R.color.disabled))))
        val shape = GradientDrawable().apply {
            cornerRadius = 8.dp.toFloat()
            color = ColorStateList(states, intArrayOf(colorOf(if (filled) R.color.accent else android.R.color.transparent), colorOf(if (filled) R.color.disabled_bg else android.R.color.transparent)))
            if (outlined && !filled) setStroke(1.dp, colorOf(R.color.outline))
        }
        background = RippleDrawable(ColorStateList.valueOf(colorOf(R.color.ripple)), shape, null)
        setOnClickListener { onClick() }
    }

    private fun colorOf(res: Int) = getColor(res)
    private fun match() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    private fun wrap() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    private val Int.dp get() = (this * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG = "Noinky"
        private const val PICK = 1
        private const val MAX_SIDE = 2048
        private const val KEY_PHOTO = "photo"
        private const val KEY_LEVELS = "levels"
        private const val KEY_DIFFUSE = "diffuse"
        private const val KEY_DEVICE = "device"
        private val DEFAULTS = intArrayOf(50, 55, 80) // brightness, contrast, colour; 50 = unchanged
    }
}
