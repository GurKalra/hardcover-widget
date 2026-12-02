package com.gurkalra.hcwidget

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random

class Strip(
    val sheet: Bitmap,
    val xPx: Int,
    val yPx: Int,
    val winW: Int,
    val winH: Int
)

class CardParts(
    val card: Bitmap,
    val titleStrip: Strip?,
    val dotsStrips: List<Strip>,
    val flameFrames: List<Bitmap>
)

object Renderer {
    private var sf: Typeface? = null
    private var times: Typeface? = null
    private var kalnia: Typeface? = null

    private val DIM = Color.argb(110, 255, 255, 255)
    private val RED = Color.parseColor("#D71921")

    private fun loadFonts(ctx: Context) {
        if (sf != null) return
        sf = ResourcesCompat.getFont(ctx, R.font.sf_telegraphic_bold) ?: Typeface.DEFAULT_BOLD
        times = ResourcesCompat.getFont(ctx, R.font.times_new_roman) ?: Typeface.SERIF
        kalnia = ResourcesCompat.getFont(ctx, R.font.kalnia_bold) ?: Typeface.SERIF
    }

    private fun canvasFor(bmp: Bitmap, dw: Float, dh: Float): Canvas {
        val c = Canvas(bmp)
        val s = minOf(bmp.width / dw, bmp.height / dh)
        c.translate((bmp.width - dw * s) / 2f, (bmp.height - dh * s) / 2f)
        c.scale(s, s)
        return c
    }

    // ---- helpers for small animated strips placed over the card ----
    private class Geo(val s: Float, val ox: Float, val oy: Float)

    private fun geo(w: Int, h: Int, dw: Float, dh: Float): Geo {
        val s = minOf(w / dw, h / dh)
        return Geo(s, (w - dw * s) / 2f, (h - dh * s) / 2f)
    }

    private fun frame(g: Geo, rect: RectF, draw: (Canvas) -> Unit): Bitmap {
        val bmp = Bitmap.createBitmap(
            ceil(rect.width() * g.s).toInt(), ceil(rect.height() * g.s).toInt(), Bitmap.Config.ARGB_8888
        )
        val c = Canvas(bmp)
        c.scale(g.s, g.s)
        c.translate(-rect.left, -rect.top)
        draw(c)
        return bmp
    }

    private fun stripOf(g: Geo, rect: RectF, sheet: Bitmap) = Strip(
        sheet,
        (g.ox + rect.left * g.s).roundToInt(), (g.oy + rect.top * g.s).roundToInt(),
        ceil(rect.width() * g.s).toInt(), ceil(rect.height() * g.s).toInt()
    )
    private fun tp(
        tf: Typeface?,
        size: Float,
        align: Paint.Align = Paint.Align.LEFT,
        spacing: Float = 0f
    ): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            typeface = tf
            textSize = size
            color = Color.WHITE
            textAlign = align
            letterSpacing = spacing
        }

    private fun drawFit(c: Canvas, text: String, x: Float, y: Float, maxW: Float, p: TextPaint) {
        val start = p.textSize
        while (p.measureText(text) > maxW && p.textSize > start * 0.6f) p.textSize -= 0.5f
        val out = if (p.measureText(text) > maxW)
            TextUtils.ellipsize(text, p, maxW, TextUtils.TruncateAt.END).toString()
        else text
        c.drawText(out, x, y, p)
    }

    // ---------------- 4x2 (design size 300 x 139) ----------------
    fun parts4x2(
        ctx: Context, b: Book, streak: Int, index: Int, count: Int,
        w: Int, h: Int, animate: Boolean
    ): CardParts {
        loadFonts(ctx)
        val dw = 300f
        val dh = 139f
        val g = geo(w, h, dw, dh)
        val card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = canvasFor(card, dw, dh)

        drawCover(c, ctx, b, RectF(12f, 12f, 89f, 127f))

        // streak
        c.drawText("DAILY", 101f, 29f, tp(sf, 13f))
        c.drawText("STREAK", 101f, 42f, tp(sf, 13f))
        drawFit(c, if (streak > 0) "$streak DAYS" else "- DAYS", 160f, 42f, 100f, tp(sf, 32f))
        if (streak <= 0) drawFlameAt(c, 272.5f, 42f, 0.45f, Color.argb(120, 255, 255, 255), 0)

        // title
        val titlePaint = tp(times, 20f, spacing = 0.04f).apply { isFakeBoldText = true }
        val title = b.title.uppercase()
        val win = 95f
        val full = titlePaint.measureText(title)
        val billboard = animate && full > win
        if (!billboard) drawFit(c, title, 101f, 80f, win, titlePaint)

        drawFit(c, "by ${b.author}", 101f, 96f, 95f, tp(times, 13f))
        drawFit(c, "${b.percent.roundToInt()}%", 282f, 90f, 84f, tp(kalnia, 34f, Paint.Align.RIGHT))

        // page dots (vertical, right edge)
        if (count > 1) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until count) {
                p.color = if (i == index) Color.WHITE else DIM
                c.drawCircle(293f, 69.5f + (i - (count - 1) / 2f) * 12f, 2.4f, p)
            }
        }

        // progress dots + pages
        val filled = (b.percent / 100f * 38).roundToInt()
        val jitter = animate && filled > 0
        drawBar(c, 103f, 282f, 108f, b.percent, withFilled = !jitter)
        c.drawText("${b.pagesRead} of ${b.pages} pages", 101f, 125f, tp(times, 11f))

        // ---- billboard title: one wide bitmap (text twice), slid by an animation ----
        var titleStrip: Strip? = null
        if (billboard) {
            val rect = RectF(101f, 62f, 101f + win, 87f)
            val period = full + 36f
            val sheetRect = RectF(101f, 62f, 101f + 2 * period, 87f)
            val sheet = frame(g, sheetRect) { cc ->
                cc.drawText(title, 101f, 80f, titlePaint)
                cc.drawText(title, 101f + period, 80f, titlePaint)
            }
            titleStrip = stripOf(g, rect, sheet)
        }

        // ---- progress dots: 3 groups that wobble independently ----
        var dotsStrips: List<Strip> = emptyList()
        if (jitter) {
            val rect = RectF(101f, 100f, 284f, 116f)
            val stepX = (282f - 103f) / 38
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            dotsStrips = (0 until 3).map { k ->
                val sheet = frame(g, rect) { cc ->
                    var i = k
                    while (i < filled) {
                        cc.drawCircle(103f + stepX * (i + 0.5f), 108f, 1.8f, dotPaint)
                        i += 3
                    }
                }
                stripOf(g, rect, sheet)
            }
        }

        // ---- flame frames ----
        val flameFrames = mutableListOf<Bitmap>()
        if (streak > 0) {
            val t = (streak / 30f).coerceIn(0f, 1f)
            val color = ColorUtils.blendARGB(Color.WHITE, RED, t)
            val scale = when {
                streak < 3 -> 0.62f
                streak < 7 -> 0.80f
                streak < 14 -> 0.95f
                else -> 1.10f
            }
            for (v in 0..1) {
                val bmp = Bitmap.createBitmap(w / 2, h / 2, Bitmap.Config.ARGB_8888)
                val cc = canvasFor(bmp, dw, dh)
                drawFlameAt(cc, 272.5f, 42f, scale, color, v)
                flameFrames.add(bmp)
            }
        }
        return CardParts(card, titleStrip, dotsStrips, flameFrames)
    }

    // ---------------- 2x2 (design size 120 x 120) ----------------
    fun card2x2(ctx: Context, b: Book, index: Int, count: Int, w: Int, h: Int): Bitmap {
        loadFonts(ctx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = canvasFor(bmp, 120f, 120f)

        drawCover(c, ctx, b, RectF(34f, 9f, 86f, 87f))
        drawFit(c, "${b.percent.roundToInt()}%", 60f, 111f, 100f, tp(kalnia, 28f, Paint.Align.CENTER))

        if (count > 1) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until count) {
                p.color = if (i == index) Color.WHITE else DIM
                c.drawCircle(110f, 60f + (i - (count - 1) / 2f) * 9f, 2.3f, p)
            }
        }
        return bmp
    }
    // ---------------- want to read ----------------
    fun want4x2(ctx: Context, pair: List<Book>, index: Int, count: Int, w: Int, h: Int): Bitmap {
        loadFonts(ctx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = canvasFor(bmp, 300f, 139f)

        val label = tp(kalnia, 28f)
        c.drawText("want", 18f, 48f, label)
        c.drawText("to", 18f, 79f, label)
        c.drawText("read", 18f, 110f, label)

        pair.forEachIndexed { i, b ->
            val x = 105f + i * 90f
            drawPlainCover(c, ctx, b, RectF(x, 15f, x + 72f, 124f))
        }

        if (count > 1) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until count) {
                p.color = if (i == index) Color.WHITE else DIM
                c.drawCircle(284f, 69.5f + (i - (count - 1) / 2f) * 12f, 2.4f, p)
            }
        }
        return bmp
    }

    fun want2x2(ctx: Context, b: Book, index: Int, count: Int, w: Int, h: Int): Bitmap {
        loadFonts(ctx)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = canvasFor(bmp, 120f, 120f)

        drawPlainCover(c, ctx, b, RectF(34f, 9f, 86f, 85f))
        drawFit(c, "wtr", 60f, 108f, 90f, tp(kalnia, 26f, Paint.Align.CENTER))

        if (count > 1) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until count) {
                p.color = if (i == index) Color.WHITE else DIM
                c.drawCircle(110f, 60f + (i - (count - 1) / 2f) * 9f, 2.3f, p)
            }
        }
        return bmp
    }

    private fun drawPlainCover(c: Canvas, ctx: Context, b: Book, r: RectF) {
        c.save()
        c.clipPath(Path().apply { addRoundRect(r, 3f, 3f, Path.Direction.CW) })
        val img = b.cover?.let { BitmapFactory.decodeFile(File(ctx.filesDir, it).path) }
        if (img != null) {
            val s = maxOf(r.width() / img.width, r.height() / img.height)
            val sw = r.width() / s
            val sh = r.height() / s
            val src = Rect(
                ((img.width - sw) / 2).toInt(), ((img.height - sh) / 2).toInt(),
                ((img.width + sw) / 2).toInt(), ((img.height + sh) / 2).toInt()
            )
            c.drawBitmap(img, src, r, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawColor(Color.rgb(43, 43, 43))
        }
        c.restore()
    }
    // ---------------- shared pieces ----------------
    private fun drawCover(c: Canvas, ctx: Context, b: Book, r: RectF) {
        val stroke = 3.0f
        val ring = RectF(r.left + stroke / 2, r.top + stroke / 2, r.right - stroke / 2, r.bottom - stroke / 2)
        val pad = stroke + 1.6f
        val dst = RectF(r.left + pad, r.top + pad, r.right - pad, r.bottom - pad)

        c.save()
        c.clipRect(dst)
        val img = b.cover?.let { BitmapFactory.decodeFile(File(ctx.filesDir, it).path) }
        if (img != null) {
            val s = maxOf(dst.width() / img.width, dst.height() / img.height)
            val sw = dst.width() / s
            val sh = dst.height() / s
            val src = Rect(
                ((img.width - sw) / 2).toInt(), ((img.height - sh) / 2).toInt(),
                ((img.width + sw) / 2).toInt(), ((img.height + sh) / 2).toInt()
            )
            c.drawBitmap(img, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawColor(Color.rgb(43, 43, 43))
        }
        c.restore()

        val path = roundedFromTop(ring, 3.5f)

        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(150, 255, 255, 255)
            pathEffect = DashPathEffect(floatArrayOf(stroke * 0.9f, stroke * 1.4f), 0f)
        })

        val seg = Path()
        val pm = PathMeasure(path, false)
        pm.getSegment(0f, pm.length * b.percent / 100f, seg, true)
        c.drawPath(seg, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = Color.WHITE
        })
    }

    private fun roundedFromTop(r: RectF, rad: Float): Path = Path().apply {
        moveTo(r.centerX(), r.top)
        lineTo(r.right - rad, r.top)
        arcTo(RectF(r.right - 2 * rad, r.top, r.right, r.top + 2 * rad), -90f, 90f)
        lineTo(r.right, r.bottom - rad)
        arcTo(RectF(r.right - 2 * rad, r.bottom - 2 * rad, r.right, r.bottom), 0f, 90f)
        lineTo(r.left + rad, r.bottom)
        arcTo(RectF(r.left, r.bottom - 2 * rad, r.left + 2 * rad, r.bottom), 90f, 90f)
        lineTo(r.left, r.top + rad)
        arcTo(RectF(r.left, r.top, r.left + 2 * rad, r.top + 2 * rad), 180f, 90f)
        lineTo(r.centerX(), r.top)
    }

    private fun drawBar(c: Canvas, x0: Float, x1: Float, y: Float, pct: Float, withFilled: Boolean = true) {
        val n = 38
        val step = (x1 - x0) / n
        val filled = (pct / 100f * n).roundToInt()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            if (i < filled) {
                if (!withFilled) continue
                p.color = Color.WHITE
            } else {
                p.color = Color.BLACK
            }
            c.drawCircle(x0 + step * (i + 0.5f), y, 1.8f, p)
        }
    }

    private fun drawFlameAt(c: Canvas, cx: Float, bottom: Float, scale: Float, color: Int, variant: Int) {
        val w = 13f * scale * (if (variant == 1) 0.92f else 1f)
        val h = 22f * scale * (if (variant == 1) 1.10f else 1f)
        drawFlame(c, cx - w / 2f, bottom - h, w, h, color)
    }

    private fun drawFlame(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        fun px(v: Float) = x + v * w
        fun py(v: Float) = y + v * h
        val outer = Path().apply {
            moveTo(px(0.50f), py(0.00f))
            cubicTo(px(0.62f), py(0.22f), px(0.95f), py(0.40f), px(0.95f), py(0.68f))
            cubicTo(px(0.95f), py(0.88f), px(0.76f), py(1.00f), px(0.50f), py(1.00f))
            cubicTo(px(0.24f), py(1.00f), px(0.05f), py(0.88f), px(0.05f), py(0.68f))
            cubicTo(px(0.05f), py(0.52f), px(0.15f), py(0.42f), px(0.25f), py(0.32f))
            cubicTo(px(0.27f), py(0.45f), px(0.33f), py(0.50f), px(0.40f), py(0.50f))
            cubicTo(px(0.36f), py(0.30f), px(0.42f), py(0.12f), px(0.50f), py(0.00f))
            close()
        }
        val inner = Path().apply {
            moveTo(px(0.50f), py(0.58f))
            cubicTo(px(0.62f), py(0.70f), px(0.72f), py(0.76f), px(0.72f), py(0.85f))
            cubicTo(px(0.72f), py(0.93f), px(0.62f), py(0.97f), px(0.50f), py(0.97f))
            cubicTo(px(0.38f), py(0.97f), px(0.28f), py(0.93f), px(0.28f), py(0.85f))
            cubicTo(px(0.28f), py(0.76f), px(0.38f), py(0.70f), px(0.50f), py(0.58f))
            close()
        }
        outer.op(inner, Path.Op.DIFFERENCE)
        c.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }
}