package io.github.dydgh2011.quest.widget

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Widget sizes, gaps and tap areas: every number that is meant to be adjusted by hand is here.
 *
 * Each entry: NAME(default, min, max, label, area color).
 * - The default is the value in use. To change it, edit the default and run the app again.
 * - The app's "Widget tuning" screen (debug builds only) changes the values live with sliders.
 *   "Copy as code" copies this whole list; paste it over the entries below to keep the changes.
 * - With area coloring on, every entry that has a color tints the area it controls.
 *
 * Units are dp (sp for text) on a widget DESIGN_WIDTH wide. Wider widgets scale everything by the
 * same ratio, within MIN_SCALE..MAX_SCALE. The three margins under "Outer margins" don't scale.
 */
enum class WidgetTuning(
    val default: Float,
    val min: Float,
    val max: Float,
    val label: String,
    /** Tint for the area this value controls when area coloring is on (translucent ARGB); null = none. */
    val areaColor: Long? = null,
) {
    // ── Overall scale ──
    DESIGN_WIDTH(280f, 180f, 400f, "Design width (smaller makes everything bigger)"),
    MIN_SCALE(0.85f, 0.5f, 1.5f, "Minimum scale"),
    MAX_SCALE(1.8f, 1f, 3f, "Maximum scale"),

    // ── Outer margins (not scaled) ──
    OUTER_INSET(8f, 0f, 24f, "Transparent margin outside the frame"),
    PADDING_H(14f, 0f, 32f, "Left and right padding inside the frame"),
    PADDING_V(12f, 0f, 32f, "Top and bottom padding inside the frame"),

    // ── Top: character | TODAY ──
    LEFT_COLUMN_SHARE(0.40f, 0.2f, 0.6f, "Character column share of the width", 0x5533CC33),
    COLUMN_GAP(10f, 0f, 30f, "Gap between the character and the list"),
    HERO_FILL(1f, 0f, 1f, "Fill the column with the character (1 = fill, 0 = whole-number scale only: more even pixels, more margin)"),

    // ── Quest row (tap areas) ──
    CHECK_TAP_SIZE(30f, 16f, 56f, "Check box tap area", 0x66FF3B30),
    CHECK_PIXEL(2.2f, 1f, 4f, "Check box pixel size (8×8 art)"),
    ROW_PADDING_V(4f, 0f, 16f, "Padding above and below the name (tap area)", 0x553C82FF),
    SCROLLBAR_GUTTER(16f, 0f, 40f, "Empty strip for the scroll bar", 0x88FFD60A),
    QUEST_TEXT_SP(12.5f, 9f, 20f, "Quest text size (sp)"),
    STAT_LABEL_SP(11f, 8f, 16f, "Stat label text size (sp)"),

    // ── Stat boxes ──
    STAT_BOX_HEIGHT(34f, 24f, 70f, "Stat box height", 0x55AF52DE),
    STAT_LABEL_EM(8f, 6f, 14f, "Stat box label size (STR etc.)"),
    STAT_VALUE_EM(13f, 9f, 22f, "Stat box number size"),
    STAT_BOX_GAP(6f, 0f, 20f, "Gap between stat boxes"),

    // ── History ──
    HISTORY_HEADER_HEIGHT(22f, 14f, 40f, "HISTORY title row height"),
    HISTORY_MARGIN(8f, 0f, 24f, "Margin beside and below the history (title and grid)"),
    HISTORY_MAX_HEIGHT_SHARE(0.34f, 0.15f, 0.5f, "Maximum grid height share (more leaves less for the character)", 0x55FF9500),

    /** Vertical gap between sections. */
    SECTION_GAP(6f, 0f, 20f, "Vertical gap between sections"),
    ;

    companion object {
        /** Area coloring by default (the tuning screen has a switch for it too). */
        const val DEBUG_AREAS = false
    }
}

/** The tuning values in effect: defaults from [WidgetTuning] unless overridden in the tuning screen. */
data class TuningValues(
    private val overrides: Map<WidgetTuning, Float> = emptyMap(),
    val debugAreas: Boolean = WidgetTuning.DEBUG_AREAS,
) {
    operator fun get(key: WidgetTuning): Float = overrides[key] ?: key.default
    fun isChanged(key: WidgetTuning): Boolean = key in overrides && overrides[key] != key.default

    /** Kotlin source for the whole entry list, with the current values as the new defaults. */
    fun toCode(): String = WidgetTuning.entries.joinToString("\n") { k ->
        val color = k.areaColor?.let { ", 0x%08X".format(it) } ?: ""
        "    ${k.name}(${fmt(this[k])}f, ${fmt(k.min)}f, ${fmt(k.max)}f, \"${k.label}\"$color),"
    }

    // "16", "0.4", "2.2" — always '.' as decimal point, whatever the phone's language
    private fun fmt(v: Float): String = String.format(java.util.Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')
}

private val Context.tuningDataStore by preferencesDataStore(name = "widget_tuning")

/**
 * Live overrides from the tuning screen, saved with DataStore so the widget (same process,
 * possibly started later) sees them. Only debuggable builds use them; release builds always
 * run on the defaults written in [WidgetTuning].
 */
class TuningStore(context: Context) {
    private val appContext = context.applicationContext
    private val store = appContext.tuningDataStore
    private val enabled = appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val debugKey = booleanPreferencesKey("debug_areas")

    val values: Flow<TuningValues> = store.data.map { prefs -> if (enabled) prefs.toValues() else TuningValues() }

    suspend fun current(): TuningValues = values.first()

    suspend fun set(key: WidgetTuning, value: Float) = write { it[floatPreferencesKey(key.name)] = value }
    suspend fun setDebugAreas(on: Boolean) = write { it[debugKey] = on }
    suspend fun reset() = write { it.clear() }

    private suspend fun write(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit(change)
        // Widgets don't observe DataStore by themselves when no session is running: redraw them.
        QuestWidget().updateAll(appContext)
    }

    private fun Preferences.toValues() = TuningValues(
        overrides = WidgetTuning.entries.mapNotNull { k -> this[floatPreferencesKey(k.name)]?.let { k to it } }.toMap(),
        debugAreas = this[debugKey] ?: WidgetTuning.DEBUG_AREAS,
    )
}
