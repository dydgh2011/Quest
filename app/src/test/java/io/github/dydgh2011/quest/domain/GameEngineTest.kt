package io.github.dydgh2011.quest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {
    private val fresh = CharacterState()

    @Test
    fun rewardsByDifficulty() {
        assertEquals(10, GameEngine.complete(fresh, Stat.STR, Difficulty.EASY).after.totalXp)
        assertEquals(20, GameEngine.complete(fresh, Stat.STR, Difficulty.NORMAL).after.totalXp)
        assertEquals(40, GameEngine.complete(fresh, Stat.STR, Difficulty.HARD).after.totalXp)
    }

    @Test
    fun statGainByDifficulty() {
        assertEquals(1, GameEngine.complete(fresh, Stat.INT, Difficulty.EASY).after.stat(Stat.INT))
        assertEquals(1, GameEngine.complete(fresh, Stat.INT, Difficulty.NORMAL).after.stat(Stat.INT))
        val hard = GameEngine.complete(fresh, Stat.INT, Difficulty.HARD).after
        assertEquals(2, hard.stat(Stat.INT))
        assertEquals(0, hard.stat(Stat.STR))
    }

    @Test
    fun completeThenUncomplete_restoresState() {
        val start = CharacterState(totalXp = 333, stats = mapOf(Stat.DEX to 5))
        val done = GameEngine.complete(start, Stat.DEX, Difficulty.HARD).after
        val undone = GameEngine.uncomplete(done, Stat.DEX, Difficulty.HARD).after
        assertEquals(start.totalXp, undone.totalXp)
        assertEquals(5, undone.stat(Stat.DEX))
    }

    @Test
    fun levelUp_isReported() {
        val update = GameEngine.complete(CharacterState(totalXp = 95), Stat.VIT, Difficulty.EASY)
        assertTrue(update.leveledUp)
        assertEquals(1, update.levelBefore)
        assertEquals(2, update.levelAfter)
    }

    @Test
    fun multipleLevelUpsAtOnce() {
        // 90 XP (Lv1) + a 340 XP gain crosses Lv2 (100) and Lv3 (220) and Lv4 (360).
        val before = CharacterState(totalXp = 90)
        val after = before.copy(totalXp = 430)
        val update = GameUpdate(before, after)
        assertEquals(1, update.levelBefore)
        assertEquals(4, update.levelAfter)
    }

    @Test
    fun uncompleteAcrossLevelBoundary_levelsDown() {
        val update = GameEngine.uncomplete(CharacterState(totalXp = 100), Stat.STR, Difficulty.EASY)
        assertEquals(2, update.levelBefore)
        assertEquals(1, update.levelAfter)
        assertFalse(update.leveledUp)
    }

    @Test
    fun uncomplete_neverGoesNegative() {
        val after = GameEngine.uncomplete(fresh, Stat.STR, Difficulty.HARD).after
        assertEquals(0, after.totalXp)
        assertEquals(0, after.stat(Stat.STR))
    }

    @Test
    fun atMaxLevel_xpStillCountsSoUndoIsExact() {
        val top = CharacterState(totalXp = Leveling.totalXpForLevel(99) + 5)
        val done = GameEngine.complete(top, Stat.STR, Difficulty.HARD)
        assertEquals(99, done.levelAfter)
        assertEquals(top.totalXp, GameEngine.uncomplete(done.after, Stat.STR, Difficulty.HARD).after.totalXp)
    }

    @Test
    fun allClearBonus_grantedOnce() {
        val first = GameEngine.settleAllClearBonus(fresh, bonusGranted = false, DayProgress(3, 3))
        assertTrue(first.bonusGranted)
        assertEquals(25, first.update.after.totalXp)

        val again = GameEngine.settleAllClearBonus(first.update.after, first.bonusGranted, DayProgress(3, 3))
        assertTrue(again.bonusGranted)
        assertEquals(25, again.update.after.totalXp)
    }

    @Test
    fun allClearBonus_revokedWhenBroken() {
        val state = CharacterState(totalXp = 125)
        val result = GameEngine.settleAllClearBonus(state, bonusGranted = true, DayProgress(2, 3))
        assertFalse(result.bonusGranted)
        assertEquals(100, result.update.after.totalXp)
    }

    @Test
    fun allClearBonus_notPaidOnEmptyDay() {
        val result = GameEngine.settleAllClearBonus(fresh, bonusGranted = false, DayProgress(0, 0))
        assertFalse(result.bonusGranted)
        assertEquals(0, result.update.after.totalXp)
    }

    @Test
    fun fullDayFlow_checkAllThenUncheckOne() {
        var state = fresh
        var granted = false
        val quests = listOf(Stat.STR to Difficulty.EASY, Stat.INT to Difficulty.NORMAL)

        quests.forEachIndexed { i, (stat, diff) ->
            state = GameEngine.complete(state, stat, diff).after
            val s = GameEngine.settleAllClearBonus(state, granted, DayProgress(i + 1, quests.size))
            state = s.update.after
            granted = s.bonusGranted
        }
        assertEquals(10 + 20 + 25, state.totalXp)

        state = GameEngine.uncomplete(state, Stat.INT, Difficulty.NORMAL).after
        val s = GameEngine.settleAllClearBonus(state, granted, DayProgress(1, 2))
        assertEquals(10, s.update.after.totalXp)
        assertFalse(s.bonusGranted)
    }
}
