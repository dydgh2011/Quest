package io.github.dydgh2011.quest.data

import io.github.dydgh2011.quest.domain.CharacterState
import io.github.dydgh2011.quest.domain.Completion
import io.github.dydgh2011.quest.domain.DailyStats
import io.github.dydgh2011.quest.domain.DayStats
import io.github.dydgh2011.quest.domain.Difficulty
import io.github.dydgh2011.quest.domain.DayProgress
import io.github.dydgh2011.quest.domain.GameStore
import io.github.dydgh2011.quest.domain.Quest
import io.github.dydgh2011.quest.domain.QuestGame
import io.github.dydgh2011.quest.domain.Stat
import io.github.dydgh2011.quest.domain.TodayView
import io.github.dydgh2011.quest.domain.ToggleOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

data class HistoryView(
    val today: LocalDate,
    /** Closed days plus today (live); days missing from the map are blank (before install). */
    val days: Map<LocalDate, DayProgress>,
    val currentStreak: Int,
    val bestStreak: Int,
)

data class WidgetData(val today: TodayView, val history: HistoryView)

/**
 * The single entry point for app screens, the widget and background work.
 * Reads are Flows that re-run whenever any table changes; writes go through [QuestGame]
 * and then call [onChanged] (which refreshes the widget).
 */
class QuestRepository(
    db: QuestDatabase,
    private val store: GameStore,
    private val game: QuestGame,
    private val onChanged: suspend () -> Unit,
) {
    private val dao = db.dao()

    // Emits once at start and again after any write to these tables.
    private val changes: Flow<Unit> =
        db.invalidationTracker.createFlow(*QuestDatabase.ALL_TABLES).map { }.conflate()

    val today: Flow<TodayView> = changes.map { game.todayView() }.distinctUntilChanged()

    val character: Flow<CharacterState> = today.map { it.character }.distinctUntilChanged()

    val quests: Flow<List<Quest>> = changes.map { store.quests() }.distinctUntilChanged()

    fun history(days: Int): Flow<HistoryView> = changes.map { loadHistory(days) }.distinctUntilChanged()

    /** Everything the home-screen widget shows, refreshed on any data change. */
    fun widgetData(historyDays: Int): Flow<WidgetData> =
        combine(today, history(historyDays)) { t, h -> WidgetData(t, h) }

    suspend fun widgetDataOnce(historyDays: Int): WidgetData = WidgetData(game.todayView(), loadHistory(historyDays))

    private suspend fun loadHistory(days: Int): HistoryView {
        val todayView = game.todayView()   // also closes any finished days first
        val today = todayView.date
        val from = today.minusDays(days.toLong() - 1)
        val closed = dao.closedDays(from.toEpochDay(), today.toEpochDay())
            .mapNotNull { e -> e.toDomain().summary?.let { it.date to it.progress } }
            .toMap()
        val character = todayView.character
        return HistoryView(today, closed + (today to todayView.progress), character.currentStreak, character.bestStreak)
    }

    /** Daily stats for the last [days] game days (today included), oldest first. */
    fun dailyStats(days: Int): Flow<List<DayStats>> = changes.map {
        val history = loadHistory(days)
        val from = history.today.minusDays(days.toLong() - 1)
        val (a, b) = from.toEpochDay() to history.today.toEpochDay()
        val completions = dao.completionsBetween(a, b).map {
            Completion(LocalDate.ofEpochDay(it.epochDay), it.questId, Stat.valueOf(it.stat), Difficulty.valueOf(it.difficulty))
        }
        val bonusDays = dao.bonusDaysBetween(a, b).map(LocalDate::ofEpochDay).toSet()
        val dates = (0 until days).map { from.plusDays(it.toLong()) }
        DailyStats.build(dates, history.days, completions, bonusDays)
    }.distinctUntilChanged()

    suspend fun todayOnce(): TodayView = game.todayView()

    /** Today's game date (4 a.m. boundary). */
    fun gameToday(): LocalDate = game.today()

    suspend fun quest(id: Long): Quest? = store.quest(id)

    suspend fun sync() {
        game.sync()
        onChanged()
    }

    suspend fun toggle(questId: Long): ToggleOutcome =
        game.toggle(questId).also { if (it is ToggleOutcome.Changed) onChanged() }

    suspend fun addQuest(quest: Quest): Long = game.addQuest(quest).also { onChanged() }

    suspend fun updateQuest(quest: Quest) {
        game.updateQuest(quest)
        onChanged()
    }

    suspend fun deleteQuest(id: Long) {
        game.deleteQuest(id)
        onChanged()
    }
}
