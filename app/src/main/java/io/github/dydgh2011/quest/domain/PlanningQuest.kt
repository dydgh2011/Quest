package io.github.dydgh2011.quest.domain

import java.time.LocalDate

/**
 * The automatic "Plan tomorrow" quest.
 *
 * - It joins TODAY's list when tomorrow has no quests yet.
 * - Once on today's list it stays for the rest of the day (adding a quest for tomorrow
 *   must not make it vanish — it completes instead).
 * - It is checked automatically while tomorrow has at least one quest, and un-checked
 *   again (XP taken back) if those quests are deleted. The user never checks it by hand.
 *
 * "Tomorrow's quests" means the real ones from [QuestSource] for today + 1, which already
 * includes open one-time TODOs that will carry over.
 */
object PlanningQuest {
    /** Real quests use positive Room ids, so a negative id can never collide. */
    const val ID = -1L
    const val NAME = "Plan tomorrow"

    fun questFor(gameDate: LocalDate): Quest = Quest(
        id = ID,
        name = NAME,
        stat = GameConfig.PLANNING_QUEST_STAT,
        difficulty = GameConfig.PLANNING_QUEST_DIFFICULTY,
        schedule = QuestSchedule.OneTime(gameDate),
    )

    /** @param alreadyOnToday whether it was already added to today's list (stored per day by the caller). */
    fun belongsToToday(alreadyOnToday: Boolean, tomorrowQuestCount: Int): Boolean =
        alreadyOnToday || tomorrowQuestCount == 0

    fun isDone(tomorrowQuestCount: Int): Boolean = tomorrowQuestCount > 0
}
