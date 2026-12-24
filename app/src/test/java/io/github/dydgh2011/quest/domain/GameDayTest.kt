package io.github.dydgh2011.quest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class GameDayTest {
    private fun at(s: String) = LocalDateTime.parse(s)
    private fun day(s: String) = LocalDate.parse(s)

    @Test
    fun before4am_belongsToPreviousDay() {
        assertEquals(day("2026-11-01"), GameDay.dateOf(at("2026-11-02T00:00")))
        assertEquals(day("2026-11-01"), GameDay.dateOf(at("2026-11-02T03:59:59")))
    }

    @Test
    fun from4am_belongsToSameDay() {
        assertEquals(day("2026-11-02"), GameDay.dateOf(at("2026-11-02T04:00")))
        assertEquals(day("2026-11-02"), GameDay.dateOf(at("2026-11-02T23:59")))
    }

    @Test
    fun boundaryAcrossMonthAndYear() {
        assertEquals(day("2026-12-31"), GameDay.dateOf(at("2027-01-01T03:00")))
    }

    @Test
    fun nextRollover() {
        assertEquals(at("2026-11-02T04:00"), GameDay.nextRollover(at("2026-11-01T23:00")))
        assertEquals(at("2026-11-02T04:00"), GameDay.nextRollover(at("2026-11-02T02:00")))
        assertEquals(at("2026-11-03T04:00"), GameDay.nextRollover(at("2026-11-02T04:00")))
    }

    @Test
    fun datesToClose_coversMissedDays() {
        assertEquals(
            listOf(day("2026-10-29"), day("2026-10-30"), day("2026-10-31")),
            GameDay.datesToClose(lastClosed = day("2026-10-28"), today = day("2026-11-01")),
        )
        assertEquals(emptyList<LocalDate>(), GameDay.datesToClose(day("2026-10-31"), day("2026-11-01")))
        assertEquals(emptyList<LocalDate>(), GameDay.datesToClose(day("2026-11-01"), day("2026-11-01")))
    }

    @Test
    fun repeatDays_useGameDate() {
        val mondayQuest = Quest(1, "Workout", Stat.STR, Difficulty.EASY, QuestSchedule.Repeating(setOf(DayOfWeek.MONDAY)))
        // 2026-11-03 is a Tuesday; at 02:00 it is still Monday's game day.
        val gameDate = GameDay.dateOf(at("2026-11-03T02:00"))
        assertTrue(mondayQuest.isScheduledOn(gameDate))
        assertFalse(mondayQuest.isScheduledOn(GameDay.dateOf(at("2026-11-03T04:00"))))
    }
}
