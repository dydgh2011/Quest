package io.github.dydgh2011.quest.domain

/**
 * Every tunable game number lives here, so balance changes touch one file.
 * The domain package is pure Kotlin (no android.* imports) so it can be unit-tested on the JVM.
 */
object GameConfig {
    /** A game day runs from 04:00 to 03:59:59 the next morning (device local time). */
    const val DAY_START_HOUR = 4

    const val MAX_LEVEL = 99

    /** XP needed to go from [level] to level + 1: 100 + 20 × (L − 1). */
    const val XP_NEXT_BASE = 100
    const val XP_NEXT_PER_LEVEL = 20

    /** Paid once per day when every scheduled quest is done; taken back if that stops being true. */
    const val ALL_CLEAR_BONUS_XP = 25

    /** The character's look changes every 10 levels: Lv1–9 = tier 1, Lv10–19 = tier 2, …, Lv90–99 = tier 10. */
    const val LEVELS_PER_EQUIPMENT_TIER = 10

    /** Reward for the automatic "plan tomorrow" quest (see [PlanningQuest]). */
    val PLANNING_QUEST_STAT = Stat.VIT
    val PLANNING_QUEST_DIFFICULTY = Difficulty.EASY

    fun rewardFor(difficulty: Difficulty): Reward = when (difficulty) {
        Difficulty.EASY -> Reward(xp = 10, statPoints = 1)
        Difficulty.NORMAL -> Reward(xp = 20, statPoints = 1)
        Difficulty.HARD -> Reward(xp = 40, statPoints = 2)
    }
}

data class Reward(val xp: Int, val statPoints: Int)
