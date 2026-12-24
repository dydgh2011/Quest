package io.github.dydgh2011.quest.widget

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Current size of each widget instance (appWidgetId → dp).
 *
 * The widget uses SizeMode.Single (the only mode the Good Lock lock screen can show), and in
 * that mode Glance does not redraw when the host resizes the widget. So the receiver records
 * every size change here, and the widget's composition observes this flow to redraw itself.
 */
object WidgetSizes {
    private val sizes = MutableStateFlow<Map<Int, DpSize>>(emptyMap())
    val flow: StateFlow<Map<Int, DpSize>> = sizes

    fun put(appWidgetId: Int, size: DpSize) {
        sizes.update { it + (appWidgetId to size) }
    }

    /**
     * Size from the options a host sends: the first entry of OPTION_APPWIDGET_SIZES (Android 12+),
     * otherwise the portrait size (min width × max height). Null if the host sent nothing usable.
     */
    fun fromOptions(options: Bundle): DpSize? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            val list = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            list?.firstOrNull()?.let { if (it.width > 0 && it.height > 0) return DpSize(it.width.dp, it.height.dp) }
        }
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return if (w > 0 && h > 0) DpSize(w.dp, h.dp) else null
    }
}
