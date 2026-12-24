package io.github.dydgh2011.quest.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import io.github.dydgh2011.quest.HeroArt
import io.github.dydgh2011.quest.R
import io.github.dydgh2011.quest.data.HistoryView
import androidx.compose.ui.graphics.toArgb
import io.github.dydgh2011.quest.ui.theme.HeatLevels
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bitmaps built at exactly the pixel size they will be shown at.
 * The launcher draws widget images with smoothing, so pixel art is only crisp when
 * nothing needs resizing: we scale by whole numbers ourselves (no filtering) and tell
 * Glance to show the bitmap at that same size.
 */
object WidgetBitmaps {
    private const val GOLD = 0xFFF2C14E.toInt()
    private const val WINDOW_BG = 0xFF0C0D14.toInt()
    /** Corner size of ui_border_window in art pixels (same as PixelFrame.WINDOW). */
    private const val FRAME_SLICE = 5

    /**
     * Every idle frame of [tier] (one unless HeroArt has animation frames), as large as fits in
     * [maxWidthPx]×[maxHeightPx].
     *
     * The shared transparent margin around the sprite (the 10 tiers are cropped to one common
     * box) is trimmed first, so the character itself fills the space. Scaling never smooths:
     * [integerOnly] keeps every art pixel the same size (2×, 3×…) but may leave a gap; otherwise
     * pixels are duplicated to fill the space exactly (a few rows/columns end up 1px thicker).
     */
    fun heroFrames(context: Context, tier: Int, maxWidthPx: Int, maxHeightPx: Int, integerOnly: Boolean): List<Bitmap> {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val frames = HeroArt.framesFor(context, tier).map { BitmapFactory.decodeResource(context.resources, it, opts) }
        val box = opaqueBounds(frames)
        val cropped = frames.map { Bitmap.createBitmap(it, box.left, box.top, box.width(), box.height()) }
        val w = box.width()
        val h = box.height()
        val fit = minOf(maxWidthPx.toFloat() / w, maxHeightPx.toFloat() / h)
        val (outW, outH) = if (integerOnly || fit < 1f) {
            val k = max(1, fit.toInt())
            w * k to h * k
        } else {
            (w * fit).toInt() to (h * fit).toInt()
        }
        return cropped.map { Bitmap.createScaledBitmap(it, outW, outH, false) }
    }

    /** Smallest rectangle holding every non-transparent pixel of all [frames] (same size each). */
    private fun opaqueBounds(frames: List<Bitmap>): android.graphics.Rect {
        val w = frames[0].width
        val h = frames[0].height
        var l = w; var t = h; var r = -1; var b = -1
        val row = IntArray(w)
        for (f in frames) for (y in 0 until h) {
            f.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) if (row[x] ushr 24 != 0) {
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > b) b = y
            }
        }
        return if (r < 0) android.graphics.Rect(0, 0, w, h) else android.graphics.Rect(l, t, r + 1, b + 1)
    }

    /**
     * The Kenney window frame (with the dark fill inside) at exactly [widthPx]×[heightPx].
     * Drawn as a nine-slice: corners stay fixed, edges stretch, each art pixel = [unit] px.
     * It is an Image behind the content rather than a widget background, because
     * launchers round off the corners of a widget's background.
     */
    fun frame(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        unit: Int,
        drawable: Int = R.drawable.ui_border_window,
        slice: Int = FRAME_SLICE,
        borderColor: Int? = null,
    ): Bitmap {
        val opts = BitmapFactory.Options().apply { inScaled = false; inMutable = true }
        val src = BitmapFactory.decodeResource(context.resources, drawable, opts)
        // Fill the inside of the frame: flood the outside from the corners, paint the rest.
        val n = src.width
        val outside = BooleanArray(n * n)
        val stack = ArrayDeque(listOf(0, n - 1, n * (n - 1), n * n - 1))
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            if (outside[i] || android.graphics.Color.alpha(src.getPixel(i % n, i / n)) > 0) continue
            outside[i] = true
            val x = i % n
            val y = i / n
            if (x > 0) stack.add(i - 1)
            if (x < n - 1) stack.add(i + 1)
            if (y > 0) stack.add(i - n)
            if (y < n - 1) stack.add(i + n)
        }
        for (i in 0 until n * n) {
            val opaque = android.graphics.Color.alpha(src.getPixel(i % n, i / n)) > 0
            if (!outside[i] && !opaque) src.setPixel(i % n, i / n, WINDOW_BG)
            if (opaque && borderColor != null) src.setPixel(i % n, i / n, borderColor)
        }
        val out = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
        val s = slice
        val c = s * unit
        val sx = intArrayOf(0, s, n - s, n)
        val dx = intArrayOf(0, c, widthPx - c, widthPx)
        val dy = intArrayOf(0, c, heightPx - c, heightPx)
        for (row in 0..2) for (col in 0..2) {
            canvas.drawBitmap(
                src,
                android.graphics.Rect(sx[col], sx[row], sx[col + 1], sx[row + 1]),
                android.graphics.Rect(dx[col], dy[row], dx[col + 1], dy[row + 1]),
                paint,
            )
        }
        return out
    }

    /**
     * Text in the Galmuri pixel font, drawn without anti-aliasing at a whole-number scale
     * (Glance can't use custom fonts, so short labels are pre-rendered as images).
     * Galmuri11 is drawn on a 12 px em, so textSize = 12 × [scale] keeps every glyph pixel square.
     */
    fun pixelText(context: Context, text: String, color: Int, scale: Int, bold: Boolean = false): Bitmap {
        val typeface = androidx.core.content.res.ResourcesCompat.getFont(
            context, if (bold) R.font.galmuri11_bold else R.font.galmuri11,
        )
        val paint = Paint().apply {
            this.typeface = typeface
            textSize = 12f * scale
            this.color = color
            isAntiAlias = false
        }
        val fm = paint.fontMetricsInt
        val w = max(1, kotlin.math.ceil(paint.measureText(text)).toInt())
        val h = max(1, fm.descent - fm.ascent)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawText(text, 0f, -fm.ascent.toFloat(), paint)
        return bmp
    }

    /**
     * 8×8-art check box, [unit] device px per art px. Auto quests use a dim border
     * because they can't be checked by hand.
     */
    fun checkBox(done: Boolean, auto: Boolean, unit: Int): Bitmap {
        val n = 8
        val bmp = Bitmap.createBitmap(n * unit, n * unit, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint().apply { color = if (auto) 0xFF9AA0B4.toInt() else 0xFFFFFFFF.toInt() }
        fun px(x: Int, y: Int, w: Int, h: Int) =
            canvas.drawRect((x * unit).toFloat(), (y * unit).toFloat(), ((x + w) * unit).toFloat(), ((y + h) * unit).toFloat(), paint)
        px(0, 0, n, 1); px(0, n - 1, n, 1); px(0, 0, 1, n); px(n - 1, 0, 1, n)
        if (done) {
            paint.color = GOLD
            px(2, 2, n - 4, n - 4)
        }
        return bmp
    }

    /**
     * GitHub-style grid: [weeks] columns (Mon at top), newest on the right.
     * Cell colour = how much of that day was done (HeatLevels), gold outline = today.
     */
    fun history(history: HistoryView, weeks: Int, maxWidthPx: Int, maxHeightPx: Int): Bitmap {
        // cell + gap, gap = cell / 4 (at least 1px)
        val byWidth = (maxWidthPx * 4) / (weeks * 5)
        val byHeight = (maxHeightPx * 4) / (7 * 5)
        val cell = max(2, minOf(byWidth, byHeight))
        val gap = max(1, cell / 4)
        val w = weeks * cell + (weeks - 1) * gap
        val h = 7 * cell + 6 * gap
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint().apply { style = Paint.Style.FILL }
        val ring = Paint().apply { style = Paint.Style.STROKE; color = GOLD; strokeWidth = max(1, cell / 5).toFloat() }
        val firstMonday = history.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L)
        for (week in 0 until weeks) for (day in 0 until 7) {
            val date = firstMonday.plusDays(week * 7L + day)
            if (date.isAfter(history.today)) continue
            fill.color = HeatLevels[history.days[date]?.heatLevel ?: 0].toArgb()
            val x = (week * (cell + gap)).toFloat()
            val y = (day * (cell + gap)).toFloat()
            canvas.drawRect(x, y, x + cell, y + cell, fill)
            if (date == history.today) {
                val i = ring.strokeWidth / 2
                canvas.drawRect(x + i, y + i, x + cell - i, y + cell - i, ring)
            }
        }
        return bmp
    }
}
