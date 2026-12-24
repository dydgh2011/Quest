package io.github.dydgh2011.quest.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalGlanceId
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.dydgh2011.quest.HeroArt
import io.github.dydgh2011.quest.MainActivity
import io.github.dydgh2011.quest.R
import io.github.dydgh2011.quest.appContainer
import io.github.dydgh2011.quest.data.WidgetData
import io.github.dydgh2011.quest.domain.Leveling
import io.github.dydgh2011.quest.domain.Stat
import io.github.dydgh2011.quest.domain.TodayItem
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

private const val HISTORY_WEEKS = 16
// +7: the first column starts on a Monday, up to 6 days before the plain range.
private const val HISTORY_DAYS = HISTORY_WEEKS * 7 + 7

// Always the same dark DQ window, in light and dark mode alike.
private fun fixed(c: Color): ColorProvider = ColorProvider(day = c, night = c)
private val White = fixed(Color.White)
private val Dim = fixed(Color(0xFF9AA0B4))
private val Gold = fixed(Color(0xFFF2C14E))
private val BarBg = fixed(Color(0xFF22252F))
private val LineColor = Color(0x669AA0B4)

class QuestWidget : GlanceAppWidget() {
    // Single: one RemoteViews per widget. Exact/Responsive send a size→layout map, which
    // Good Lock LockStar (lock screen host) can't apply — it stayed on "Loading widget data."
    // We read the real size from the widget options instead (see widgetSize()).
    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = context.appContainer.repository
        val tuningStore = context.appContainer.tuning
        // Load once before the first frame so the widget never flashes empty.
        val initial = repository.widgetDataOnce(HISTORY_DAYS)
        val initialTuning = tuningStore.current()
        provideContent {
            // While the widget session is alive it follows the database (and the tuning screen)
            // directly; after it ends, updateAll() from either one starts a new session.
            val flow = remember { repository.widgetData(HISTORY_DAYS) }
            val data by flow.collectAsState(initial)
            val tuning by remember { tuningStore.values }.collectAsState(initialTuning)
            WidgetContent(data, tuning)
        }
    }
}

private fun open(vararg params: androidx.glance.action.ActionParameters.Pair<out Any>): Action =
    actionStartActivity<MainActivity>(actionParametersOf(*params))

/** Layout picked from the widget's current size (the user can resize it on the home screen). */
private enum class WidgetLayout {
    /** ~2×2: character, level, XP bar, streak. */
    SMALL,
    /** ~4×2: character on the left, today's quests on the right. */
    WIDE,
    /** 4×4 (default): everything. */
    FULL,
}

private fun layoutFor(width: Float, height: Float): WidgetLayout = when {
    width < 220f -> WidgetLayout.SMALL   // narrow: the quest list would be unreadable
    height < 240f -> WidgetLayout.WIDE   // 2 rows tall; the 4×4 minimum is 250dp
    else -> WidgetLayout.FULL
}

private const val GOLD_ARGB = 0xFFF2C14E.toInt()
private const val WHITE_ARGB = 0xFFFFFFFF.toInt()
private const val DIM_ARGB = 0xFF9AA0B4.toInt()


/**
 * Every size in the widget, derived from the widget's real size.
 * Launchers give very different cell sizes (emulator vs. Galaxy A34), so nothing is a fixed dp:
 * [s] scales text, boxes and gaps from a 280dp-wide design; the hero is sized from the height
 * that is actually left over, so the window never looks empty.
 */
private class Metrics(val density: Float, widthDp: Float, heightDp: Float, val t: TuningValues) {
    /** Transparent margin outside the frame and padding inside it, in dp (not scaled). */
    val outerInset = t[WidgetTuning.OUTER_INSET]
    val padH = t[WidgetTuning.PADDING_H]
    val padV = t[WidgetTuning.PADDING_V]
    val contentW = widthDp - 2 * (outerInset + padH)
    val contentH = heightDp - 2 * (outerInset + padV)
    val s = (contentW / t[WidgetTuning.DESIGN_WIDTH]).coerceIn(t[WidgetTuning.MIN_SCALE], t[WidgetTuning.MAX_SCALE])

    /** Size from a tuning value, scaled. */
    fun dp(key: WidgetTuning) = dp(t[key])

    fun dp(v: Float) = (v * s).dp
    fun sp(v: Float) = (v * s).sp
    fun px(dpValue: Float) = (dpValue * density).roundToInt()

    /** Pixel-font scale so the 12px Galmuri em is about [emDp] tall. */
    fun fontScale(emDp: Float) = max(1, (emDp * s * density / 12f).roundToInt())

    val gap = t[WidgetTuning.SECTION_GAP] * s
    val statBoxH = t[WidgetTuning.STAT_BOX_HEIGHT] * s
    val historyHeaderH = t[WidgetTuning.HISTORY_HEADER_HEIGHT] * s
    /** Max height of the history grid (share set in WidgetTuning), leaving room for the hero. */
    val gridMaxH = contentH * t[WidgetTuning.HISTORY_MAX_HEIGHT_SHARE]
    /** Empty strip on the right of each quest row: the list's scrollbar (which Glance can't hide) runs there. */
    val scrollbarGutter = t[WidgetTuning.SCROLLBAR_GUTTER] * s
    val leftColW = contentW * t[WidgetTuning.LEFT_COLUMN_SHARE]
    val checkUnit = max(1, (t[WidgetTuning.CHECK_PIXEL] * s * density).roundToInt())
}

@Composable
private fun WidgetContent(data: WidgetData, tuning: TuningValues) {
    val context = LocalContext.current
    val size = widgetSize()
    val density = context.resources.displayMetrics.density
    val layout = layoutFor(size.width.value, size.height.value)
    val m = Metrics(density, size.width.value, size.height.value, tuning)

    val frameW = ((size.width.value - 2 * m.outerInset) * density).toInt()
    val frameH = ((size.height.value - 2 * m.outerInset) * density).toInt()
    val frame = remember(frameW, frameH) {
        WidgetBitmaps.frame(context, frameW, frameH, max(1, (1.2f * m.s * density).roundToInt()))
    }

    // Small transparent margin so the frame never touches the launcher's clipped corners.
    Box(GlanceModifier.fillMaxSize().padding(m.outerInset.dp)) {
        PixelImage(frame, density, "")
        val inner = GlanceModifier.fillMaxSize().padding(horizontal = m.padH.dp, vertical = m.padV.dp)
        when (layout) {
            WidgetLayout.FULL -> FullLayout(data, inner, m)
            WidgetLayout.WIDE -> TopSection(data, m, inner, topH = m.contentH)
            WidgetLayout.SMALL -> SmallLayout(data, inner, m)
        }
    }
}

/** Pixel-font label rendered as a bitmap (Glance can't use custom fonts). */
@Composable
private fun PixelText(text: String, color: Int, m: Metrics, emDp: Float, bold: Boolean = true) {
    val context = LocalContext.current
    val scale = m.fontScale(emDp)
    val bmp = remember(text, color, scale, bold) { WidgetBitmaps.pixelText(context, text, color, scale, bold) }
    PixelImage(bmp, m.density, text)
}

/**
 * 4×4 layout:
 * [character | TODAY list] on top, four framed stat boxes, then the HISTORY grid across the full width.
 */
@Composable
private fun FullLayout(data: WidgetData, modifier: GlanceModifier, m: Metrics) {
    val margin = m.dp(WidgetTuning.HISTORY_MARGIN).value
    val gridW = m.contentW - 2 * margin
    val historyBmp = remember(data.history, gridW, m.gridMaxH) {
        WidgetBitmaps.history(data.history, HISTORY_WEEKS, m.px(gridW), m.px(m.gridMaxH))
    }
    val gridH = historyBmp.height / m.density
    // Whatever height the fixed parts don't need goes to the top section.
    val topH = m.contentH - (m.statBoxH + m.historyHeaderH + gridH + margin + 3 * m.gap)
    val openHistory = open(WidgetLinks.Destination to WidgetLinks.HISTORY)
    Column(modifier) {
        TopSection(data, m, GlanceModifier.fillMaxWidth().defaultWeight(), topH)
        Spacer(GlanceModifier.height(m.gap.dp))
        StatBoxes(data, m)
        Spacer(GlanceModifier.height(m.gap.dp))
        Row(
            GlanceModifier.fillMaxWidth().height(m.historyHeaderH.dp).padding(horizontal = margin.dp).clickable(openHistory),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelText("HISTORY", WHITE_ARGB, m, emDp = 15f)
            Spacer(GlanceModifier.defaultWeight())
            Text("${data.today.character.currentStreak}-day streak", style = TextStyle(color = Dim, fontSize = m.sp(13f)))
        }
        Spacer(GlanceModifier.height((m.gap * 0.6f).dp))
        Box(
            GlanceModifier.fillMaxWidth().padding(start = margin.dp, end = margin.dp, bottom = margin.dp)
                .clickable(openHistory).area(WidgetTuning.HISTORY_MAX_HEIGHT_SHARE, m),
            contentAlignment = Alignment.Center,
        ) {
            PixelImage(historyBmp, m.density, "history")
        }
    }
}

@Composable
private fun SmallLayout(data: WidgetData, modifier: GlanceModifier, m: Metrics) {
    Box(modifier, contentAlignment = Alignment.Center) { CharacterColumn(data, m) }
}

/** Character on the left (~40%), today's quests on the right. [topH] is the height it gets, in dp. */
@Composable
private fun TopSection(data: WidgetData, m: Metrics, modifier: GlanceModifier, topH: Float) {
    Row(modifier) {
        Box(
            GlanceModifier.width(m.leftColW.dp).fillMaxHeight()
                .clickable(open(WidgetLinks.Destination to WidgetLinks.CHARACTER))
                .area(WidgetTuning.LEFT_COLUMN_SHARE, m),
            contentAlignment = Alignment.BottomStart,   // character sits right above the stats
        ) {
            CharacterSide(data, m, topH)
        }
        Spacer(GlanceModifier.width(m.dp(WidgetTuning.COLUMN_GAP)))
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            QuestHeader(data, m)
            Spacer(GlanceModifier.height(m.dp(4f)))
            Box(GlanceModifier.defaultWeight().fillMaxWidth()) { QuestList(data, m) }
        }
    }
}

/** Hero sprite, LV, XP bar and XP text. The hero takes whatever height the text leaves. */
@Composable
private fun CharacterSide(data: WidgetData, m: Metrics, topH: Float) {
    val progress = data.today.character.progress
    val tier = Leveling.equipmentTierFor(progress.level)
    // LV line (~1.3× its em) + gaps + bar + XP text line, with a little slack
    val textBlockH = (17f * 1.2f + 6f + 5f + 7f + 4f + 12f * 1.5f + 2f) * m.s
    val heroH = (topH - textBlockH).coerceAtLeast(36f)
    Column(GlanceModifier.fillMaxWidth()) {
        HeroImage(tier, m.leftColW, heroH, m)
        Spacer(GlanceModifier.height(m.dp(6f)))
        PixelText("LV ${progress.level}", GOLD_ARGB, m, emDp = 17f)
        Spacer(GlanceModifier.height(m.dp(5f)))
        XpBar(data, m)
        Spacer(GlanceModifier.height(m.dp(4f)))
        Text(
            if (progress.isMaxLevel) "MAX" else "${progress.xpIntoLevel}/${progress.xpForNext} XP",
            style = TextStyle(color = Dim, fontSize = m.sp(12f)),
        )
    }
}

/** Four framed boxes: small dim label over a big value. Tapping opens the character screen. */
@Composable
private fun StatBoxes(data: WidgetData, m: Metrics) {
    val context = LocalContext.current
    val gapDp = m.dp(WidgetTuning.STAT_BOX_GAP).value
    val boxWdp = (m.contentW - 3 * gapDp) / 4f
    val unit = max(1, (1.2f * m.s * m.density).roundToInt())
    val boxBmp = remember(boxWdp, m.statBoxH, m.density) {
        WidgetBitmaps.frame(
            context, m.px(boxWdp), m.px(m.statBoxH), unit,
            drawable = R.drawable.ui_border_card, slice = 6, borderColor = DIM_ARGB,
        )
    }
    Row(GlanceModifier.fillMaxWidth().clickable(open(WidgetLinks.Destination to WidgetLinks.CHARACTER))) {
        Stat.entries.forEachIndexed { i, stat ->
            if (i > 0) Spacer(GlanceModifier.width(gapDp.dp))
            Box(GlanceModifier.width(boxWdp.dp).height(m.statBoxH.dp), contentAlignment = Alignment.Center) {
                PixelImage(boxBmp, m.density, "")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelText(stat.label, DIM_ARGB, m, emDp = m.t[WidgetTuning.STAT_LABEL_EM], bold = false)
                    Spacer(GlanceModifier.height(m.dp(1f)))
                    PixelText("${data.today.character.stat(stat)}", WHITE_ARGB, m, emDp = m.t[WidgetTuning.STAT_VALUE_EM])
                }
                // the frame image is opaque, so the colour-mode tint goes on top instead of behind
                if (m.t.debugAreas) Box(GlanceModifier.fillMaxSize().area(WidgetTuning.STAT_BOX_HEIGHT, m)) {}
            }
        }
    }
}

/** Hero above level / XP / streak, centred (2×2). */
@Composable
private fun CharacterColumn(data: WidgetData, m: Metrics) {
    val character = data.today.character
    val progress = character.progress
    val tier = Leveling.equipmentTierFor(progress.level)
    val heroDp = (m.contentH - 70f * m.s).coerceAtLeast(32f)
    Column(
        GlanceModifier.fillMaxWidth().clickable(open(WidgetLinks.Destination to WidgetLinks.CHARACTER)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeroImage(tier, m.contentW, heroDp, m)
        Spacer(GlanceModifier.height(m.dp(4f)))
        PixelText("LV ${progress.level}", GOLD_ARGB, m, emDp = 16f)
        Spacer(GlanceModifier.height(m.dp(4f)))
        XpBar(data, m)
        Spacer(GlanceModifier.height(m.dp(3f)))
        Text("${character.currentStreak}-day streak", style = TextStyle(color = White, fontSize = m.sp(11f)))
    }
}

@Composable
private fun XpBar(data: WidgetData, m: Metrics) {
    val progress = data.today.character.progress
    val fraction = if (progress.xpForNext == 0) 1f else progress.xpIntoLevel.toFloat() / progress.xpForNext
    LinearProgressIndicator(
        progress = fraction.coerceIn(0f, 1f),
        modifier = GlanceModifier.fillMaxWidth().height(m.dp(7f)),
        color = Gold,
        backgroundColor = BarBg,
    )
}

@Composable
private fun QuestHeader(data: WidgetData, m: Metrics) {
    val p = data.today.progress
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PixelText("TODAY", WHITE_ARGB, m, emDp = 15f)
        Spacer(GlanceModifier.defaultWeight())
        Text("${p.completed}/${p.scheduled}", style = TextStyle(color = Dim, fontSize = m.sp(13f)))
    }
}

/** Today's quests — the only scrolling part of the widget. */
@Composable
private fun QuestList(data: WidgetData, m: Metrics) {
    val checks = remember(m.checkUnit) {
        mapOf(
            (false to false) to WidgetBitmaps.checkBox(false, false, m.checkUnit),
            (true to false) to WidgetBitmaps.checkBox(true, false, m.checkUnit),
            (false to true) to WidgetBitmaps.checkBox(false, true, m.checkUnit),
            (true to true) to WidgetBitmaps.checkBox(true, true, m.checkUnit),
        )
    }
    if (data.today.items.isEmpty()) {
        Text("No quests today", style = TextStyle(color = Dim, fontSize = m.sp(13f)))
    } else {
        LazyColumn(GlanceModifier.fillMaxSize()) {
            items(data.today.items, itemId = { it.quest.id }) { item ->
                QuestRow(item, data.today.date, checks.getValue(item.done to item.isAuto), m)
            }
        }
    }
}

@Composable
private fun QuestRow(item: TodayItem, today: LocalDate, check: Bitmap, m: Metrics) {
    val onName = if (item.isAuto) {
        // planning quest: open the editor for a TODO tomorrow
        open(WidgetLinks.Destination to WidgetLinks.EDIT, WidgetLinks.Date to today.plusDays(1).toEpochDay())
    } else {
        open(WidgetLinks.Destination to WidgetLinks.EDIT, WidgetLinks.QuestId to item.quest.id)
    }
    val color = if (item.done) Dim else White
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // generous tap target around the small box
        val box = GlanceModifier.size(m.dp(WidgetTuning.CHECK_TAP_SIZE)).area(WidgetTuning.CHECK_TAP_SIZE, m)
        Box(
            if (item.isAuto) box
            else box.clickable(actionRunCallback<ToggleQuestAction>(actionParametersOf(WidgetLinks.QuestId to item.quest.id))),
            contentAlignment = Alignment.Center,
        ) {
            PixelImage(check, m.density, if (item.done) "Done" else "Not done")
        }
        Text(
            item.quest.name,
            modifier = GlanceModifier.defaultWeight().clickable(onName).padding(vertical = m.dp(WidgetTuning.ROW_PADDING_V))
                .area(WidgetTuning.ROW_PADDING_V, m),
            style = TextStyle(
                color = color,
                fontSize = m.sp(m.t[WidgetTuning.QUEST_TEXT_SP]),
                textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
            ),
            maxLines = 1,
        )
        if (item.isAuto) Text("Auto ", style = TextStyle(color = Gold, fontSize = m.sp(10f)))
        Text(item.quest.stat.label, style = TextStyle(color = Dim, fontSize = m.sp(m.t[WidgetTuning.STAT_LABEL_SP])))
        // the list's scrollbar (which Glance can't hide or move) runs over this empty strip
        Spacer(GlanceModifier.width(m.scrollbarGutter.dp).height(m.dp(WidgetTuning.CHECK_TAP_SIZE)).area(WidgetTuning.SCROLLBAR_GUTTER, m))
    }
}

/**
 * The widget's real size in dp. SizeMode.Single makes LocalSize the declared minimum and
 * Glance doesn't redraw on resize, so we follow [WidgetSizes] (filled by the receiver on every
 * resize) and fall back to the options the host stored for this widget.
 */
@Composable
private fun widgetSize(): DpSize {
    val context = LocalContext.current
    val glanceId = LocalGlanceId.current
    val appWidgetId = remember(glanceId) { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }
    val sizes by WidgetSizes.flow.collectAsState()
    sizes[appWidgetId]?.let { return it }
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
    return WidgetSizes.fromOptions(options) ?: LocalSize.current
}

/**
 * The hero sprite at an integer scale. With idle frames (HeroArt.ANIMATE) it is a ViewFlipper
 * embedded as plain RemoteViews — the only way a widget can animate — otherwise a still image.
 */
@Composable
private fun HeroImage(tier: Int, widthDp: Float, heightDp: Float, m: Metrics) {
    val context = LocalContext.current
    val integerOnly = m.t[WidgetTuning.HERO_FILL] < 0.5f
    val frames = remember(tier, widthDp, heightDp, m.density, integerOnly) {
        WidgetBitmaps.heroFrames(context, tier, m.px(widthDp), m.px(heightDp), integerOnly)
    }
    if (frames.size == 1) {
        PixelImage(frames[0], m.density, "hero")
        return
    }
    val views = remember(frames) {
        RemoteViews(context.packageName, R.layout.widget_hero_flipper).apply {
            setInt(R.id.hero_flipper, "setFlipInterval", HeroArt.FRAME_MS)
            frames.forEach { bmp ->
                addView(R.id.hero_flipper, RemoteViews(context.packageName, R.layout.widget_hero_frame).apply {
                    setImageViewBitmap(R.id.hero_frame, bmp)
                })
            }
        }
    }
    AndroidRemoteViews(
        views,
        GlanceModifier.size((frames[0].width / m.density).dp, (frames[0].height / m.density).dp),
    )
}

/**
 * Colour mode (tuning screen switch or WidgetTuning.DEBUG_AREAS): paints the area that [key]
 * controls in that key's colour, like an element highlight in browser dev tools.
 */
private fun GlanceModifier.area(key: WidgetTuning, m: Metrics): GlanceModifier {
    val color = key.areaColor ?: return this
    return if (m.t.debugAreas) background(Color(color)) else this
}

/** Shows a bitmap at exactly its own pixel size, so the launcher doesn't resample it. */
@Composable
private fun PixelImage(bitmap: Bitmap, density: Float, description: String) {
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = description,
        modifier = GlanceModifier.size((bitmap.width / density).dp, (bitmap.height / density).dp),
    )
}
