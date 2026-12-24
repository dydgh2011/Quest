package io.github.dydgh2011.quest.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The 4 a.m. day boundary. Everything that asks "which day is it?" (today's quests,
 * all-clear, streak, history) must go through here instead of LocalDate.now().
 */
object GameDay {
    private val dayStart: LocalTime = LocalTime.of(GameConfig.DAY_START_HOUR, 0)

    /** 03:59 on the 2nd → the 1st; 04:00 on the 2nd → the 2nd. */
    fun dateOf(dateTime: LocalDateTime): LocalDate =
        dateTime.minusHours(GameConfig.DAY_START_HOUR.toLong()).toLocalDate()

    /** The next moment a game day ends (strictly after [now]); used to schedule the day-close job. */
    fun nextRollover(now: LocalDateTime): LocalDateTime {
        val todayStart = now.toLocalDate().atTime(dayStart)
        return if (now.isBefore(todayStart)) todayStart else todayStart.plusDays(1)
    }

    /**
     * Game days that have ended but were not closed yet, oldest first: every date after
     * [lastClosed] and before [today]. Covers days when the phone was off.
     */
    fun datesToClose(lastClosed: LocalDate, today: LocalDate): List<LocalDate> =
        generateSequence(lastClosed.plusDays(1)) { it.plusDays(1) }
            .takeWhile { it.isBefore(today) }
            .toList()
}
