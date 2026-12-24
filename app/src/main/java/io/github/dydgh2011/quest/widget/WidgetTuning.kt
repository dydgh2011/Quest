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
 * 위젯 크기·간격·터치 영역 조정값 — 손으로 바꿔도 되는 숫자는 전부 여기 있다.
 *
 * 각 줄: 이름(기본값, 최소, 최대, 이름표, 색칠 모드 색).
 * - 기본값이 실제로 쓰이는 값이다. 바꾸려면 기본값을 고치고 ▶ Run.
 * - 앱의 "위젯 조정" 화면(디버그 빌드 전용)에서 슬라이더로 바로 바꿔 보고,
 *   "코드로 복사"를 누르면 이 목록 전체가 복사된다 → 이 파일의 목록 자리에 붙여 넣으면 영구 반영.
 * - 색칠 모드를 켜면 색이 있는 항목의 영역이 그 색으로 칠해진다.
 *
 * 단위는 dp(글자는 sp)이고 DESIGN_WIDTH 폭 위젯 기준이다. 위젯이 더 넓으면
 * MIN_SCALE~MAX_SCALE 범위에서 같은 비율로 커진다. (여백 3개는 배율 적용 안 됨)
 */
enum class WidgetTuning(
    val default: Float,
    val min: Float,
    val max: Float,
    val label: String,
    /** 색칠 모드에서 이 값이 정하는 영역의 색 (반투명 ARGB). null = 칠하지 않음. */
    val areaColor: Long? = null,
) {
    // ── 전체 배율 ──
    DESIGN_WIDTH(280f, 180f, 400f, "설계 기준 폭 (작게 하면 전체가 커짐)"),
    MIN_SCALE(0.85f, 0.5f, 1.5f, "최소 배율"),
    MAX_SCALE(1.8f, 1f, 3f, "최대 배율"),

    // ── 바깥 여백 (배율 적용 안 됨) ──
    OUTER_INSET(8f, 0f, 24f, "테두리 바깥 투명 여백"),
    PADDING_H(14f, 0f, 32f, "테두리 안쪽 좌우 여백"),
    PADDING_V(12f, 0f, 32f, "테두리 안쪽 위아래 여백"),

    // ── 위쪽: 캐릭터 | TODAY ──
    LEFT_COLUMN_SHARE(0.40f, 0.2f, 0.6f, "캐릭터 열 폭 비율", 0x5533CC33),
    COLUMN_GAP(10f, 0f, 30f, "캐릭터 열 ↔ 목록 간격"),
    HERO_FILL(1f, 0f, 1f, "캐릭터 꽉 채우기 (1=칸을 채움, 0=정수 배율만: 더 고르지만 여백 생김)"),

    // ── 퀘스트 한 줄 (터치 영역) ──
    CHECK_TAP_SIZE(30f, 16f, 56f, "체크칸 터치 범위", 0x66FF3B30),
    CHECK_PIXEL(2.2f, 1f, 4f, "체크칸 그림 픽셀 크기 (8×8 그림)"),
    ROW_PADDING_V(4f, 0f, 16f, "이름 터치 위아래 여백", 0x553C82FF),
    SCROLLBAR_GUTTER(16f, 0f, 40f, "스크롤바 빈 칸", 0x88FFD60A),
    QUEST_TEXT_SP(12.5f, 9f, 20f, "퀘스트 글자 크기(sp)"),
    STAT_LABEL_SP(11f, 8f, 16f, "스탯 라벨 글자 크기(sp)"),

    // ── 스탯 상자 ──
    STAT_BOX_HEIGHT(34f, 24f, 70f, "스탯 상자 높이", 0x55AF52DE),
    STAT_LABEL_EM(8f, 6f, 14f, "스탯 상자 이름(STR 등) 글자 크기"),
    STAT_VALUE_EM(13f, 9f, 22f, "스탯 상자 숫자 글자 크기"),
    STAT_BOX_GAP(6f, 0f, 20f, "스탯 상자 사이 간격"),

    // ── 히스토리 ──
    HISTORY_HEADER_HEIGHT(22f, 14f, 40f, "HISTORY 제목 줄 높이"),
    HISTORY_MARGIN(8f, 0f, 24f, "히스토리(제목+격자) 좌우·아래 여백"),
    HISTORY_MAX_HEIGHT_SHARE(0.34f, 0.15f, 0.5f, "격자 최대 높이 비율 (늘리면 캐릭터 쪽이 줄어듦)", 0x55FF9500),

    /** 구역 사이 세로 간격. */
    SECTION_GAP(6f, 0f, 20f, "구역 사이 세로 간격"),
    ;

    companion object {
        /** 색칠 모드 기본값 (조정 화면 스위치로도 켤 수 있음). */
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
