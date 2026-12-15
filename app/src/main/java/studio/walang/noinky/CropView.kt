package studio.walang.noinky

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View

/** Crop window shaped like the target screen: pinch to zoom, drag to pan, [rotate] in 90° steps. Shows colour adjustments live. */
class CropView(context: Context) : View(context) {
    var bitmap: Bitmap? = null
        set(v) { v?.density = Bitmap.DENSITY_NONE; field = v; fit(); changed() }
    var colors = ColorMatrix()
        set(v) { field = v; paint.colorFilter = ColorMatrixColorFilter(v); changed() }
    var onChange: () -> Unit = {}
    var hint = ""
    /** Width / height of the target screen. Changing it starts the crop over. */
    var aspect = 1f
        set(v) {
            if (v == field) return
            field = v
            // Same pixel height means no onSizeChanged, so refit here.
            if (width > 0 && (width / v).toInt() == height) { fit(); changed() } else { refit = true; requestLayout() }
        }
    private var refit = false

    private val m = Matrix()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val frame = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = context.getColor(R.color.outline) }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text2)
        textAlign = Paint.Align.CENTER
        textSize = 16 * context.resources.displayMetrics.scaledDensity
    }
    private var lastX = 0f
    private var lastY = 0f
    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            m.postScale(d.scaleFactor, d.scaleFactor, d.focusX, d.focusY); changed(); return true
        }
    })

    init { contentDescription = "Crop area. Pinch to zoom, drag to move the photo." }

    fun reset() { fit(); changed() }

    /** Turns 90°, rescaling so the photo covers a non-square frame as much as before (the user's zoom is kept). */
    fun rotate() {
        val b = bitmap
        if (b == null) { m.postRotate(90f, width / 2f, height / 2f); changed(); return }
        val before = coverRatio(bounds(b))
        m.postRotate(90f, width / 2f, height / 2f)
        val f = coverRatio(bounds(b)) / before
        m.postScale(f, f, width / 2f, height / 2f)
        val r = bounds(b)
        m.postTranslate(nudge(r.left, r.right, width), nudge(r.top, r.bottom, height))
        changed()
    }

    private fun bounds(b: Bitmap) = RectF(0f, 0f, b.width.toFloat(), b.height.toFloat()).also(m::mapRect)

    /** Scale needed to just cover the frame, relative to the current scale. */
    private fun coverRatio(r: RectF) = maxOf(width / r.width(), height / r.height())

    /** The crop at [w]x[h] with colour adjustments applied. */
    fun render(w: Int, h: Int): IntArray {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.scale(w / width.toFloat(), h / height.toFloat())
        bitmap?.let { c.drawBitmap(it, m, paint) }
        return IntArray(w * h).also { out.getPixels(it, 0, w, 0, 0, w, h) }
    }

    private fun fit() {
        val b = bitmap ?: return
        if (width == 0) return
        val s = maxOf(width / b.width.toFloat(), height / b.height.toFloat())
        m.setScale(s, s)
        m.postTranslate((width - b.width * s) / 2, (height - b.height * s) / 2)
    }

    private fun changed() { invalidate(); if (width > 0 && bitmap != null) onChange() }

    override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec((MeasureSpec.getSize(w) / aspect).toInt(), MeasureSpec.EXACTLY))

    // Fit on first layout or a new aspect, so any other resize keeps the user's crop.
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { if (ow == 0 || refit) { refit = false; fit() }; changed() }

    override fun onDraw(c: Canvas) {
        val b = bitmap
        if (b == null) {
            c.drawColor(context.getColor(R.color.surface))
            c.drawText(hint, width / 2f, height / 2f, hintPaint)
        } else {
            c.drawColor(Color.WHITE)
            c.drawBitmap(b, m, paint)
        }
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), frame)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        if (bitmap == null) {
            if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
            return true
        }
        parent.requestDisallowInterceptTouchEvent(true)
        scaler.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX = e.x; lastY = e.y }
            MotionEvent.ACTION_POINTER_UP -> {
                val keep = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(keep); lastY = e.getY(keep)
            }
            MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1 && !scaler.isInProgress) {
                m.postTranslate(e.x - lastX, e.y - lastY); lastX = e.x; lastY = e.y; changed()
            }
        }
        return true
    }
}

/** Shift that pulls a covering span back over [0, size]; a span narrower than the frame is left where it is. */
internal fun nudge(lo: Float, hi: Float, size: Int) =
    if (hi - lo >= size - 0.5f) minOf(0f, -lo) + maxOf(0f, size - hi) else 0f
