package app.motonav.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.view.TextureView
import android.view.View
import android.view.ViewGroup

/**
 * Πάνω στον χάρτη του αυτοκινήτου: ταχύτητα, όριο και κάμερα, μέσα στο ελεύθερο κομμάτι της οθόνης.
 * Με το γυάλινο στυλ τα κουτάκια θολώνουν τον χάρτη από πίσω (όπως στο κινητό).
 */
class CarOverlay(context: Context, private val mapRoot: View) : View(context) {
    private val dp = resources.displayMetrics.density
    private var speed: Int? = null
    private var limit: Int? = null
    private var camera: String? = null
    private var visible: Rect? = null
    var glass = false

    private var texture: TextureView? = null
    private var backdrop: Bitmap? = null
    private var tiny: Bitmap? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val saturate = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.8f) })
    }

    fun set(speedKmh: Int?, limitKmh: Int?, cameraText: String?, area: Rect?) {
        if (speedKmh == speed && limitKmh == limit && cameraText == camera && area == visible) return
        speed = speedKmh
        limit = limitKmh
        camera = cameraText
        visible = area
        invalidate()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (glass && (speed != null || camera != null)) {
                grab()
                invalidate()
            }
            postDelayed(this, FRAME_MS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    /** Αντίγραφο του χάρτη σε 1/4 ανάλυση (το θόλωμα δεν χρειάζεται περισσότερη). */
    private fun grab() {
        val t = texture ?: findTexture(mapRoot)?.also { texture = it } ?: return
        if (!t.isAvailable || width <= 0 || height <= 0) return
        val w = (width / 4).coerceAtLeast(1)
        val h = (height / 4).coerceAtLeast(1)
        val b = backdrop?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { backdrop = it }
        runCatching { t.getBitmap(b) }
        if (Build.VERSION.SDK_INT < 31) tiny = Bitmap.createScaledBitmap(b, (w / 4).coerceAtLeast(1), (h / 4).coerceAtLeast(1), true)
    }

    private fun findTexture(v: View): TextureView? {
        if (v is TextureView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findTexture(v.getChildAt(i))?.let { return it }
        return null
    }

    override fun onDraw(c: Canvas) {
        val v = visible ?: Rect(0, 0, width, height)
        val gap = GAP * dp
        val box = BOX * dp
        val camH = CAM_H * dp
        text.textSize = 18 * dp
        val camW = camera?.let { text.measureText(it) + 2 * PAD * dp }
        val (sp, lim, cam) = CarLogic.layout(
            v.left.toFloat(), v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat(), gap,
            box, limit?.let { box }, camW, camH,
        )
        speed?.let { s ->
            val r = RectF(sp.left, sp.top, sp.right, sp.bottom)
            panel(c, r, RADIUS * dp)
            val over = limit != null && s > limit!! + 3
            text.color = if (over) OVER else Color.WHITE
            text.textSize = 30 * dp
            c.drawText(s.toString(), r.centerX(), r.centerY() + 6 * dp, text)
            text.color = Color.argb(200, 255, 255, 255)
            text.textSize = 12 * dp
            c.drawText("km/h", r.centerX(), r.bottom - 10 * dp, text)
        }
        if (lim != null) limit?.let { l ->
            val r = RectF(lim.left, lim.top, lim.right, lim.bottom)
            val ring = 7 * dp
            fill.style = Paint.Style.FILL
            fill.color = Color.WHITE
            c.drawOval(r, fill)
            fill.style = Paint.Style.STROKE
            fill.strokeWidth = ring
            fill.color = OVER
            c.drawOval(RectF(r.left + ring / 2, r.top + ring / 2, r.right - ring / 2, r.bottom - ring / 2), fill)
            fill.style = Paint.Style.FILL
            text.color = Color.BLACK
            text.textSize = (if (l >= 100) 22 else 26) * dp
            c.drawText(l.toString(), r.centerX(), r.centerY() + 9 * dp, text)
        }
        if (cam != null) camera?.let { t ->
            val r = RectF(cam.left, cam.top, cam.right, cam.bottom)
            panel(c, r, camH / 2, warn = true)
            text.color = Color.WHITE
            text.textSize = 18 * dp
            c.drawText(t, r.centerX(), r.centerY() + 6 * dp, text)
        }
    }

    /** Κουτάκι: γυάλινο (θολός χάρτης + σκούρο φίλτρο + λεπτό λευκό περίγραμμα) ή συμπαγές σκούρο. */
    private fun panel(c: Canvas, r: RectF, radius: Float, warn: Boolean = false) {
        val path = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
        val b = backdrop
        if (glass && b != null) {
            c.save()
            c.clipPath(path)
            blurred(c, b, r)
            c.restore()
            fill.style = Paint.Style.FILL
            fill.color = if (warn) Color.argb(150, 200, 40, 40) else Color.argb(90, 0, 0, 0)
            c.drawPath(path, fill)
            fill.style = Paint.Style.STROKE
            fill.strokeWidth = 1 * dp
            fill.color = Color.argb(56, 255, 255, 255)
            c.drawPath(path, fill)
        } else {
            fill.style = Paint.Style.FILL
            fill.color = if (warn) Color.argb(235, 190, 30, 30) else Color.argb(235, 28, 28, 30)
            c.drawPath(path, fill)
        }
        fill.style = Paint.Style.FILL
    }

    private val node: RenderNode? = if (Build.VERSION.SDK_INT >= 31) RenderNode("carGlass") else null

    private fun blurred(c: Canvas, b: Bitmap, r: RectF) {
        val sx = b.width.toFloat() / width
        val sy = b.height.toFloat() / height
        val m = BLUR * dp
        val src = Rect(((r.left - m) * sx).toInt(), ((r.top - m) * sy).toInt(), ((r.right + m) * sx).toInt(), ((r.bottom + m) * sy).toInt())
        val dst = RectF(r.left - m, r.top - m, r.right + m, r.bottom + m)
        val n = node
        if (n != null && Build.VERSION.SDK_INT >= 31 && c.isHardwareAccelerated) {
            n.setPosition(0, 0, dst.width().toInt().coerceAtLeast(1), dst.height().toInt().coerceAtLeast(1))
            n.setRenderEffect(RenderEffect.createBlurEffect(BLUR * dp / 2, BLUR * dp / 2, Shader.TileMode.CLAMP))
            val rec = n.beginRecording()
            rec.drawBitmap(b, src, RectF(0f, 0f, dst.width(), dst.height()), saturate)
            n.endRecording()
            c.save()
            c.translate(dst.left, dst.top)
            c.drawRenderNode(n)
            c.restore()
        } else {
            val t = tiny ?: return
            val tx = t.width.toFloat() / width
            val ty = t.height.toFloat() / height
            c.drawBitmap(t, Rect((dst.left * tx).toInt(), (dst.top * ty).toInt(), (dst.right * tx).toInt(), (dst.bottom * ty).toInt()), dst, saturate)
        }
    }

    companion object {
        const val GAP = 12f
        const val BOX = 72f
        const val CAM_H = 48f
        const val PAD = 16f
        const val RADIUS = 18f
        const val BLUR = 24f
        const val FRAME_MS = 66L
        val OVER = Color.rgb(220, 40, 40)

        fun cameraText(title: String, distanceM: Double, maxspeed: Int?): String =
            listOfNotNull("⚠ $title", maxspeed?.let { "$it" }, CarText.km(distanceM)).joinToString(" · ")
    }
}
