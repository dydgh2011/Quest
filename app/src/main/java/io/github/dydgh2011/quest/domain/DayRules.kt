package io.github.dydgh2011.quest.domain

/**
 * One step of the end-of-day processing. v1 has only [StreakRule]; later rules
 * (e.g. an HP penalty) are added to the list passed to [DayCloser].
 */
interface DayRule {
    fun apply(state: CharacterState, day: DaySummary): CharacterState
}

/** All-clear extends the streak, a failed day resets it, a day with nothing scheduled is skipped. */
object StreakRule : DayRule {
    override fun apply(state: CharacterState, day: DaySummary): CharacterState = when (day.result) {
        DayResult.ALL_CLEAR -> {
            val streak = state.currentStreak + 1
            state.copy(currentStreak = streak, bestStreak = maxOf(state.bestStreak, streak))
        }
        DayResult.FAILED -> state.copy(currentStreak = 0)
        DayResult.NEUTRAL -> state
    }
}

class DayCloser(private val rules: List<DayRule> = listOf(StreakRule)) {
    /** Runs every rule over each finished day, oldest day first. */
    fun close(state: CharacterState, days: List<DaySummary>): CharacterState =
        days.sortedBy { it.date }.fold(state) { s, day ->
            rules.fold(s) { acc, rule -> rule.apply(acc, day) }
        }
}
