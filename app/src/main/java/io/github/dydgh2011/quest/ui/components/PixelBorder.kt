package io.github.dydgh2011.quest.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.dydgh2011.quest.R
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A Kenney "Fantasy UI Borders" frame (CC0), stored at 1 image pixel = 1 art pixel
 * in res/drawable-nodpi (nodpi: Android must not rescale it per screen density).
 */
enum class PixelFrame(@param:DrawableRes val res: Int, val slice: Int) {
    /** Double rounded frame — main DQ-style windows. */
    WINDOW(R.drawable.ui_border_window, 5),
    /** Clipped corners — list cards. */
    CARD(R.drawable.ui_border_card, 6),
    /** Plain square — chips and check boxes. */
    BOX(R.drawable.ui_border_box, 1),
}

/** Size of one art pixel on screen. Rounded to whole device pixels in [pixelFrame]. */
val ArtPixel: Dp = 2.dp

/** Thickness the frame occupies on each side; use as minimum content padding. */
fun PixelFrame.inset(): Dp = ArtPixel * slice

/**
 * Draws [frame] as a nine-slice around the element: corners stay fixed, edges stretch.
 * Each art pixel becomes a whole number of device pixels and is drawn with no filtering,
 * so the lines stay sharp instead of blurring on non-integer densities.
 */
@Composable
fun Modifier.pixelFrame(frame: PixelFrame, tint: Color, fill: Color? = null): Modifier {
    val image = ImageBitmap.imageResource(frame.res)
    val unit = with(LocalDensity.current) { max(1, ArtPixel.toPx().roundToInt()) }
    return drawBehind { drawNineSlice(image, frame.slice, unit, tint, fill) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNineSlice(
    image: ImageBitmap,
    slice: Int,
    unit: Int,
    tint: Color,
    fill: Color?,
) {
    val w = size.width.roundToInt()
    val h = size.height.roundToInt()
    val c = slice * unit
    if (fill != null) {
        // Inset by one art pixel so the fill doesn't poke out of rounded/clipped corners.
        drawRect(fill, androidx.compose.ui.geometry.Offset(unit.toFloat(), unit.toFloat()),
            androidx.compose.ui.geometry.Size((w - 2 * unit).toFloat(), (h - 2 * unit).toFloat()))
    }
    val iw = image.width
    val ih = image.height
    val filter = ColorFilter.tint(tint, BlendMode.SrcIn)
    // Source columns/rows: [0, slice), [slice, size - slice), [size - slice, size)
    val sx = intArrayOf(0, slice, iw - slice)
    val sw = intArrayOf(slice, iw - 2 * slice, slice)
    val sy = intArrayOf(0, slice, ih - slice)
    val sh = intArrayOf(slice, ih - 2 * slice, slice)
    val dx = intArrayOf(0, c, w - c)
    val dw = intArrayOf(c, w - 2 * c, c)
    val dy = intArrayOf(0, c, h - c)
    val dh = intArrayOf(c, h - 2 * c, c)
    for (row in 0..2) for (col in 0..2) {
        if (row == 1 && col == 1) continue // frame centre is empty
        if (dw[col] <= 0 || dh[row] <= 0) continue
        drawImage(
            image,
            srcOffset = IntOffset(sx[col], sy[row]),
            srcSize = IntSize(sw[col], sh[row]),
            dstOffset = IntOffset(dx[col], dy[row]),
            dstSize = IntSize(dw[col], dh[row]),
            colorFilter = filter,
            filterQuality = FilterQuality.None,
        )
    }
}
