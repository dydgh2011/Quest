package io.github.dydgh2011.quest.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DayRulesTest {
    private val start = LocalDate.parse("2026-11-02") // Monday

    private fun summary(offset: Long, completed: Int, scheduled: Int) =
        DaySummary(start.plusDays(offset), DayProgress(completed, scheduled))

    @Test
    fun dayResult() {
        assertEquals(DayResult.ALL_CLEAR, summary(0, 3, 3).result)
        assertEquals(DayResult.FAILED, summary(0, 2, 3).result)
        assertEquals(DayResult.FAILED, summary(0, 0, 3).result)
        assertEquals(DayResult.NEUTRAL, summary(0, 0, 0).result)
    }

    @Test
    fun streak_growsBreaksAndKeepsBest() {
        val days = listOf(
            summary(0, 2, 2), // clear → 1
            summary(1, 1, 1), // clear → 2
            summary(2, 0, 0), // neutral → 2
            summary(3, 3, 3), // clear → 3
            summary(4, 1, 2), // fail → 0
            summary(5, 1, 1), // clear → 1
        )
        val end = DayCloser().close(CharacterState(), days)
        assertEquals(1, end.currentStreak)
        assertEquals(3, end.bestStreak)
    }

    @Test
    fun neutralDay_neitherBreaksNorExtends() {
        val state = CharacterState(currentStreak = 5, bestStreak = 5)
        assertEquals(state, StreakRule.apply(state, summary(0, 0, 0)))
    }

    @Test
    fun closer_processesDaysOldestFirst() {
        // Given out of order: fail on day 0, clear on day 1 → streak must end at 1, not 0.
        val end = DayCloser().close(CharacterState(), listOf(summary(1, 1, 1), summary(0, 0, 1)))
        assertEquals(1, end.currentStreak)
    }

    @Test
    fun closer_runsAllRulesInOrder() {
        val log = mutableListOf<String>()
        val a = object : DayRule {
            override fun apply(state: CharacterState, day: DaySummary) = state.also { log += "a${day.date.dayOfMonth}" }
        }
        val b = object : DayRule {
            override fun apply(state: CharacterState, day: DaySummary) = state.also { log += "b${day.date.dayOfMonth}" }
        }
        DayCloser(listOf(a, b)).close(CharacterState(), listOf(summary(0, 0, 0), summary(1, 0, 0)))
        assertEquals(listOf("a2", "b2", "a3", "b3"), log)
    }

    @Test
    fun repeatScheduleSource_filtersByWeekday() = runBlocking {
        val quests = listOf(
            Quest(1, "Workout", Stat.STR, Difficulty.EASY, QuestSchedule.Repeating(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))),
            Quest(2, "Reading", Stat.INT, Difficulty.NORMAL, QuestSchedule.Repeating(setOf(DayOfWeek.TUESDAY))),
        )
        val source = UserQuestSource { quests }
        assertEquals(listOf(1L), source.questsFor(start).map { it.id })
        assertEquals(listOf(2L), source.questsFor(start.plusDays(1)).map { it.id })
        assertEquals(emptyList<Long>(), source.questsFor(start.plusDays(3)).map { it.id })
    }

    @Test
    fun manualVerifier_alwaysApproves() = runBlocking {
        val quest = Quest(1, "Water", Stat.VIT, Difficulty.EASY, QuestSchedule.Repeating(DayOfWeek.entries.toSet()))
        assertTrue(ManualCheckVerifier.verify(quest, start) is Verification.Approved)
    }

    @Test
    fun heatLevel_followsShareDone() {
        assertEquals(0, DayProgress(0, 0).heatLevel)  // nothing scheduled
        assertEquals(0, DayProgress(0, 4).heatLevel)  // nothing done
        assertEquals(1, DayProgress(1, 4).heatLevel)  // 25%
        assertEquals(2, DayProgress(2, 4).heatLevel)  // 50%
        assertEquals(3, DayProgress(3, 4).heatLevel)  // 75%
        assertEquals(4, DayProgress(4, 4).heatLevel)  // all clear
        assertEquals(1, DayProgress(1, 3).heatLevel)  // 33%
        assertEquals(2, DayProgress(2, 3).heatLevel)  // 67%
    }
}
