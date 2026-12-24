package io.github.dydgh2011.quest.domain

import java.time.LocalDate

/** What happened on one game day, for the history charts. */
data class DayStats(
    val date: LocalDate,
    /** Null for days with no record (before install). */
    val progress: DayProgress?,
    /** XP earned that day: quest rewards plus the all-clear bonus if it was paid. */
    val xp: Int,
    val statGains: Map<Stat, Int>,
) {
    /** Share of the day's quests done, 0..1, or null if nothing was scheduled. */
    val completionRate: Float?
        get() = progress?.takeIf { it.scheduled > 0 }?.let { it.completed.toFloat() / it.scheduled }
}

object DailyStats {
    /**
     * One [DayStats] per date in [dates] (oldest first). Rewards come from the stored completions,
     * which keep the stat and difficulty they were checked with, so later edits don't rewrite history.
     */
    fun build(
        dates: List<LocalDate>,
        progress: Map<LocalDate, DayProgress>,
        completions: List<Completion>,
        bonusDays: Set<LocalDate>,
    ): List<DayStats> {
        val byDate = completions.groupBy { it.date }
        return dates.map { date ->
            val done = byDate[date].orEmpty()
            val rewards = done.map { it.stat to GameConfig.rewardFor(it.difficulty) }
            val bonus = if (date in bonusDays) GameConfig.ALL_CLEAR_BONUS_XP else 0
            DayStats(
                date = date,
                progress = progress[date],
                xp = rewards.sumOf { it.second.xp } + bonus,
                statGains = rewards.groupBy({ it.first }, { it.second.statPoints }).mapValues { it.value.sum() },
            )
        }
    }
}
