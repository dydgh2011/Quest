package io.github.dydgh2011.quest.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DailyStatsTest {
    private val d1 = LocalDate.parse("2026-11-02")
    private val d2 = d1.plusDays(1)
    private val d3 = d1.plusDays(2)

    @Test
    fun sumsRewardsBonusAndStatsPerDay() {
        val stats = DailyStats.build(
            dates = listOf(d1, d2, d3),
            progress = mapOf(d1 to DayProgress(2, 2), d2 to DayProgress(1, 3)),
            completions = listOf(
                Completion(d1, 1, Stat.STR, Difficulty.HARD),   // 40 xp, STR +2
                Completion(d1, 2, Stat.INT, Difficulty.EASY),   // 10 xp, INT +1
                Completion(d2, 1, Stat.STR, Difficulty.NORMAL), // 20 xp, STR +1
            ),
            bonusDays = setOf(d1),
        )
        assertEquals(listOf(d1, d2, d3), stats.map { it.date })
        assertEquals(40 + 10 + 25, stats[0].xp)
        assertEquals(mapOf(Stat.STR to 2, Stat.INT to 1), stats[0].statGains)
        assertEquals(1f, stats[0].completionRate)
        assertEquals(20, stats[1].xp)
        assertEquals(1f / 3, stats[1].completionRate!!, 1e-6f)
        assertEquals(0, stats[2].xp)
        assertNull(stats[2].completionRate)  // no record that day
    }
}
