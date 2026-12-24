package io.github.dydgh2011.quest.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class QuestGameTest {
    private val store = FakeGameStore()
    private var clock = LocalDateTime.parse("2026-11-02T10:00") // Monday
    private val game = QuestGame(store, now = { clock })

    private val mon = LocalDate.parse("2026-11-02")
    private val everyDay = QuestSchedule.Repeating(DayOfWeek.entries.toSet())

    private fun quest(name: String, schedule: QuestSchedule = everyDay, difficulty: Difficulty = Difficulty.EASY) =
        Quest(0, name, Stat.STR, difficulty, schedule)

    private fun TodayView.names() = items.map { it.quest.name to it.done }

    @Test
    fun firstLaunch_showsPlanningQuestBecauseTomorrowIsEmpty() = runBlocking {
        val view = game.todayView()
        assertEquals(listOf(PlanningQuest.NAME to false), view.names())
        assertEquals(mon.minusDays(1), store.lastClosed)
    }

    @Test
    fun addingTomorrowsQuest_autoCompletesPlanning_andDeletingRevertsIt() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout"))
        var view = game.todayView()
        assertEquals(listOf("Workout" to false, PlanningQuest.NAME to true), view.names())
        assertEquals(10, view.character.totalXp)
        assertEquals(1, view.character.stat(Stat.VIT))

        game.deleteQuest(id)
        view = game.todayView()
        assertEquals(listOf(PlanningQuest.NAME to false), view.names())
        assertEquals(0, view.character.totalXp)
        assertEquals(0, view.character.stat(Stat.VIT))
    }

    @Test
    fun checkAll_paysBonus_uncheckTakesItBack() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout"))
        game.toggle(id)
        assertEquals(10 + 10 + 25, store.characterState.totalXp)
        assertTrue(store.days.getValue(mon).bonusGranted)

        game.toggle(id)
        assertEquals(10, store.characterState.totalXp)
        assertFalse(store.days.getValue(mon).bonusGranted)
    }

    @Test
    fun toggle_reportsLevelUp() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout", difficulty = Difficulty.HARD))
        store.characterState = CharacterState(totalXp = 70)
        val outcome = game.toggle(id) as ToggleOutcome.Changed
        assertTrue(outcome.update.leveledUp)
    }

    @Test
    fun planningAndOffDayQuests_cannotBeToggled() = runBlocking {
        game.sync()
        val sundayOnly = game.addQuest(quest("Laundry", QuestSchedule.Repeating(setOf(DayOfWeek.SUNDAY))))
        assertEquals(ToggleOutcome.AutoQuest, game.toggle(PlanningQuest.ID))
        assertEquals(ToggleOutcome.NotToday, game.toggle(sundayOnly))
        assertEquals(ToggleOutcome.NotFound, game.toggle(999))
    }

    @Test
    fun rejectedVerification_changesNothing() = runBlocking {
        val strict = QuestGame(store, now = { clock }, verifier = object : CompletionVerifier {
            override suspend fun verify(quest: Quest, gameDate: LocalDate) = Verification.Rejected("no photo")
        })
        strict.sync()
        val id = strict.addQuest(quest("Workout"))
        val xp = store.characterState.totalXp
        assertEquals(ToggleOutcome.Rejected("no photo"), strict.toggle(id))
        assertEquals(xp, store.characterState.totalXp)
    }

    @Test
    fun dayClose_streakGrowsThenBreaksOverMissedDays() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout"))
        game.toggle(id) // Monday all clear (Workout + planning)

        clock = LocalDateTime.parse("2026-11-03T05:00") // Tuesday
        game.sync()
        assertEquals(DayResult.ALL_CLEAR, store.days.getValue(mon).summary?.result)
        assertEquals(1, store.characterState.currentStreak)
        // Tomorrow already has Workout, so no planning quest on Tuesday.
        assertEquals(listOf("Workout" to false), game.todayView().names())

        clock = LocalDateTime.parse("2026-11-05T05:00") // Thursday; phone was off Tue–Wed
        game.sync()
        assertEquals(DayResult.FAILED, store.days.getValue(mon.plusDays(1)).summary?.result)
        assertEquals(DayResult.FAILED, store.days.getValue(mon.plusDays(2)).summary?.result)
        assertEquals(0, store.characterState.currentStreak)
        assertEquals(1, store.characterState.bestStreak)
        assertEquals(mon.plusDays(2), store.lastClosed)
    }

    @Test
    fun checkBefore4am_countsForPreviousDay() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout"))
        clock = LocalDateTime.parse("2026-11-03T02:30") // still Monday's game day
        game.toggle(id)
        assertEquals(listOf(mon), store.completions.filter { it.questId == id }.map { it.date })

        clock = LocalDateTime.parse("2026-11-03T04:01")
        game.sync()
        assertEquals(DayResult.ALL_CLEAR, store.days.getValue(mon).summary?.result)
    }

    @Test
    fun oneTimeTodo_carriesOverAndFailsMissedDay() = runBlocking {
        game.sync()
        game.addQuest(quest("Water", everyDay)) // keeps planning quest out of later days
        val todo = game.addQuest(quest("Assignment", QuestSchedule.OneTime(mon)))

        clock = LocalDateTime.parse("2026-11-03T10:00")
        val tuesday = game.todayView()
        assertTrue(tuesday.items.any { it.quest.id == todo && !it.done })
        assertEquals(DayResult.FAILED, store.days.getValue(mon).summary?.result)

        game.toggle(todo)
        clock = LocalDateTime.parse("2026-11-04T10:00")
        assertFalse(game.todayView().items.any { it.quest.id == todo })
    }

    @Test
    fun newDailyQuest_doesNotAffectUnclosedPastDays() = runBlocking {
        game.sync()
        game.toggle(PlanningQuest.ID) // no-op, planning is automatic
        clock = LocalDateTime.parse("2026-11-04T10:00") // Wednesday, Mon–Tue not closed yet
        // Add before sync can run: addQuest syncs first, so Mon/Tue are judged without it.
        game.addQuest(quest("Workout"))
        assertEquals(DayResult.FAILED, store.days.getValue(mon).summary?.result) // planning undone
        assertEquals(DaySummary(mon.plusDays(1), DayProgress(0, 0)), store.days.getValue(mon.plusDays(1)).summary)
    }

    @Test
    fun editingTodaysQuestToAnotherWeekday_refundsIt() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout"))
        game.toggle(id)
        val q = store.quests.getValue(id)
        game.updateQuest(q.copy(schedule = QuestSchedule.Repeating(setOf(DayOfWeek.SUNDAY))))
        assertFalse(game.todayView().items.any { it.quest.id == id })
        assertTrue(store.completions.none { it.questId == id })
    }

    @Test
    fun repeatedSync_writesNothing() = runBlocking {
        game.sync()
        val id = game.addQuest(quest("Workout"))
        game.toggle(id)
        store.writes = 0
        game.sync()
        game.todayView()
        assertEquals(0, store.writes)
    }
}
