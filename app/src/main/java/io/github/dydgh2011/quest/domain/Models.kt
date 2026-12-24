package io.github.dydgh2011.quest.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Quest category = the stat it raises. Add a new entry (e.g. CHA) to extend;
 * code iterates over [Stat.entries] instead of hard-coding the four.
 */
enum class Stat(val label: String) {
    STR("STR"),
    INT("INT"),
    DEX("DEX"),
    VIT("VIT"),
}

enum class Difficulty { EASY, NORMAL, HARD }

/** When a quest shows up in a day's list. All dates here are game dates (see [GameDay]). */
sealed interface QuestSchedule {
    /**
     * Daily quest: shows on the chosen weekdays (all seven = every day), starting at [startDate]
     * so a quest created today does not reach back into days that are not closed yet.
     */
    data class Repeating(
        val days: Set<DayOfWeek>,
        val startDate: LocalDate = LocalDate.MIN,
    ) : QuestSchedule

    /**
     * One-time TODO: shows from [date] and keeps carrying over to each next day until done.
     * Every missed day still counts it as scheduled-but-not-done (so that day fails).
     * [doneOn] is the game day it was checked, or null while still open.
     */
    data class OneTime(val date: LocalDate, val doneOn: LocalDate? = null) : QuestSchedule
}

data class Quest(
    val id: Long,
    val name: String,
    val stat: Stat,
    val difficulty: Difficulty,
    val schedule: QuestSchedule,
) {
    /** [gameDate] must already be a game date (see [GameDay]), so 02:00 Tuesday counts as Monday. */
    fun isScheduledOn(gameDate: LocalDate): Boolean = when (schedule) {
        is QuestSchedule.Repeating ->
            gameDate.dayOfWeek in schedule.days && !gameDate.isBefore(schedule.startDate)
        is QuestSchedule.OneTime ->
            !gameDate.isBefore(schedule.date) &&
                (schedule.doneOn == null || !gameDate.isAfter(schedule.doneOn))
    }
}

/**
 * The whole persistent character. Level is derived from [totalXp] instead of stored,
 * so undoing a completion is just subtracting XP — level-downs come for free.
 */
data class CharacterState(
    val totalXp: Int = 0,
    val stats: Map<Stat, Int> = Stat.entries.associateWith { 0 },
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
) {
    val level: Int get() = Leveling.levelFor(totalXp)
    val progress: LevelProgress get() = Leveling.progressFor(totalXp)
    fun stat(stat: Stat): Int = stats[stat] ?: 0
}

/** How many of a day's scheduled quests are done. */
data class DayProgress(val completed: Int, val scheduled: Int) {
    val isAllClear: Boolean get() = scheduled > 0 && completed >= scheduled

    /**
     * GitHub-style intensity for the history grid: 0 = nothing done (or nothing scheduled),
     * 1 = under half, 2 = half or more, 3 = three quarters or more, 4 = all clear.
     */
    val heatLevel: Int
        get() = when {
            scheduled == 0 || completed == 0 -> 0
            completed >= scheduled -> 4
            completed * 4 >= scheduled * 3 -> 3
            completed * 2 >= scheduled -> 2
            else -> 1
        }
}

enum class DayResult { ALL_CLEAR, FAILED, NEUTRAL }

/** A finished game day, as handed to the [DayRule]s at day close. */
data class DaySummary(val date: LocalDate, val progress: DayProgress) {
    val result: DayResult
        get() = when {
            progress.scheduled == 0 -> DayResult.NEUTRAL
            progress.isAllClear -> DayResult.ALL_CLEAR
            else -> DayResult.FAILED
        }
}
