package io.github.dydgh2011.quest.domain

/** Where the character is inside the current level, for the XP bar. */
data class LevelProgress(
    val level: Int,
    /** XP earned since reaching [level]. At max level this equals [xpForNext] (bar shown full). */
    val xpIntoLevel: Int,
    /** XP needed to leave [level]; at max level, the requirement of the last level-up. */
    val xpForNext: Int,
    val isMaxLevel: Boolean,
)

object Leveling {
    /** XP needed to go from [level] to level + 1. */
    fun xpToNext(level: Int): Int =
        GameConfig.XP_NEXT_BASE + GameConfig.XP_NEXT_PER_LEVEL * (level - 1)

    /** Total XP at which [level] is reached (level 1 = 0). */
    fun totalXpForLevel(level: Int): Int {
        var total = 0
        for (l in 1 until level) total += xpToNext(l)
        return total
    }

    /**
     * Total XP keeps counting past the cap, so un-checking a quest at Lv99 stays exact;
     * only the displayed level stops at [GameConfig.MAX_LEVEL].
     */
    fun levelFor(totalXp: Int): Int {
        var level = 1
        var remaining = totalXp
        while (level < GameConfig.MAX_LEVEL && remaining >= xpToNext(level)) {
            remaining -= xpToNext(level)
            level++
        }
        return level
    }

    fun progressFor(totalXp: Int): LevelProgress {
        val level = levelFor(totalXp)
        return if (level >= GameConfig.MAX_LEVEL) {
            val last = xpToNext(GameConfig.MAX_LEVEL - 1)
            LevelProgress(level, last, last, isMaxLevel = true)
        } else {
            LevelProgress(level, totalXp - totalXpForLevel(level), xpToNext(level), isMaxLevel = false)
        }
    }

    /** Lv1–9 → 1, Lv10–19 → 2, …, Lv90–99 → 10. Matches sprite names hero_tier_01 … hero_tier_10. */
    fun equipmentTierFor(level: Int): Int = level / GameConfig.LEVELS_PER_EQUIPMENT_TIER + 1

    /** Levels left until the next look, or null when already on the last tier. */
    fun levelsToNextTier(level: Int): Int? {
        val nextTierLevel = equipmentTierFor(level) * GameConfig.LEVELS_PER_EQUIPMENT_TIER
        return if (nextTierLevel > GameConfig.MAX_LEVEL) null else nextTierLevel - level
    }
}
