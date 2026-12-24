package io.github.dydgh2011.quest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelingTest {
    @Test
    fun xpToNext_followsFormula() {
        assertEquals(100, Leveling.xpToNext(1))
        assertEquals(120, Leveling.xpToNext(2))
        assertEquals(280, Leveling.xpToNext(10))
    }

    @Test
    fun levelFor_boundaries() {
        assertEquals(1, Leveling.levelFor(0))
        assertEquals(1, Leveling.levelFor(99))
        assertEquals(2, Leveling.levelFor(100))
        assertEquals(2, Leveling.levelFor(219))
        assertEquals(3, Leveling.levelFor(220))
    }

    @Test
    fun levelFor_matchesTotalXpForEveryLevel() {
        for (level in 2..GameConfig.MAX_LEVEL) {
            val threshold = Leveling.totalXpForLevel(level)
            assertEquals(level, Leveling.levelFor(threshold))
            assertEquals(level - 1, Leveling.levelFor(threshold - 1))
        }
    }

    @Test
    fun levelIsCappedAt99() {
        val huge = Leveling.totalXpForLevel(GameConfig.MAX_LEVEL) + 1_000_000
        assertEquals(99, Leveling.levelFor(huge))
        val progress = Leveling.progressFor(huge)
        assertTrue(progress.isMaxLevel)
        assertEquals(progress.xpForNext, progress.xpIntoLevel)
    }

    @Test
    fun progressFor_midLevel() {
        val p = Leveling.progressFor(150)
        assertEquals(LevelProgress(level = 2, xpIntoLevel = 50, xpForNext = 120, isMaxLevel = false), p)
    }

    @Test
    fun equipmentTiers() {
        assertEquals(1, Leveling.equipmentTierFor(1))
        assertEquals(1, Leveling.equipmentTierFor(9))
        assertEquals(2, Leveling.equipmentTierFor(10))
        assertEquals(3, Leveling.equipmentTierFor(20))
        assertEquals(10, Leveling.equipmentTierFor(90))
        assertEquals(10, Leveling.equipmentTierFor(99))
    }

    @Test
    fun levelsToNextTier() {
        assertEquals(9, Leveling.levelsToNextTier(1))
        assertEquals(10, Leveling.levelsToNextTier(10))
        assertEquals(1, Leveling.levelsToNextTier(89))
        assertNull(Leveling.levelsToNextTier(90))
        assertNull(Leveling.levelsToNextTier(99))
    }
}
