package io.github.dydgh2011.quest.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class QuestScheduleTest {
    private val mon = LocalDate.parse("2026-11-02")
    private val tue = mon.plusDays(1)
    private val wed = mon.plusDays(2)
    private val thu = mon.plusDays(3)

    private fun todo(date: LocalDate, doneOn: LocalDate? = null) =
        Quest(10, "Submit assignment", Stat.INT, Difficulty.HARD, QuestSchedule.OneTime(date, doneOn))

    @Test
    fun oneTime_notShownBeforeItsDate() {
        assertFalse(todo(tue).isScheduledOn(mon))
        assertTrue(todo(tue).isScheduledOn(tue))
    }

    @Test
    fun oneTime_carriesOverUntilDone() {
        val open = todo(mon)
        assertTrue(open.isScheduledOn(tue))
        assertTrue(open.isScheduledOn(thu))
    }

    @Test
    fun oneTime_stopsAfterTheDayItWasDone() {
        val done = todo(mon, doneOn = wed)
        assertTrue(done.isScheduledOn(mon)) // missed: still counted, so Monday failed
        assertTrue(done.isScheduledOn(wed)) // shown as done on Wednesday
        assertFalse(done.isScheduledOn(thu))
    }

    @Test
    fun missedTodo_failsEachDayUntilDone() {
        val done = todo(mon, doneOn = wed)
        val days = listOf(mon, tue, wed).map { d ->
            val scheduled = if (done.isScheduledOn(d)) 1 else 0
            val completed = if (d == wed) 1 else 0
            DaySummary(d, DayProgress(completed, scheduled))
        }
        assertEquals(listOf(DayResult.FAILED, DayResult.FAILED, DayResult.ALL_CLEAR), days.map { it.result })
        assertEquals(1, DayCloser().close(CharacterState(), days).currentStreak)
    }

    @Test
    fun planningQuest_appearsWhenTomorrowIsEmpty() {
        assertTrue(PlanningQuest.belongsToToday(alreadyOnToday = false, tomorrowQuestCount = 0))
        assertFalse(PlanningQuest.belongsToToday(alreadyOnToday = false, tomorrowQuestCount = 2))
    }

    @Test
    fun planningQuest_staysAndCompletesOnceTomorrowHasQuests() {
        // It was added this morning; the user then made a quest for tomorrow.
        assertTrue(PlanningQuest.belongsToToday(alreadyOnToday = true, tomorrowQuestCount = 1))
        assertTrue(PlanningQuest.isDone(tomorrowQuestCount = 1))
        // ...and deleted it again.
        assertFalse(PlanningQuest.isDone(tomorrowQuestCount = 0))
    }

    @Test
    fun planningQuest_rewardIsVitEasy() {
        val q = PlanningQuest.questFor(mon)
        assertEquals(PlanningQuest.ID, q.id)
        val after = GameEngine.complete(CharacterState(), q.stat, q.difficulty).after
        assertEquals(10, after.totalXp)
        assertEquals(1, after.stat(Stat.VIT))
    }

    @Test
    fun openTodoCountsAsTomorrowsQuest() = runBlocking {
        val quests = listOf(
            Quest(1, "Workout", Stat.STR, Difficulty.EASY, QuestSchedule.Repeating(setOf(DayOfWeek.MONDAY))),
            todo(mon),
        )
        val source = UserQuestSource { quests }
        // Tuesday has no repeating quest, but the open TODO carries over, so no planning quest.
        val tomorrow = source.questsFor(tue)
        assertEquals(listOf(10L), tomorrow.map { it.id })
        assertFalse(PlanningQuest.belongsToToday(alreadyOnToday = false, tomorrowQuestCount = tomorrow.size))
    }
}
