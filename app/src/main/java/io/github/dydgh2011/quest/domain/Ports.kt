package io.github.dydgh2011.quest.domain

import java.time.LocalDate

/**
 * Swappable slots for later features. v1 ships the simplest implementation of each;
 * the rest of the app depends only on the interface.
 */

/** Supplies the quests for a game day. Later: an AI assistant suggesting daily quests. */
interface QuestSource {
    suspend fun questsFor(gameDate: LocalDate): List<Quest>
}

/**
 * v1: the user's own quests (repeating dailies + one-time TODOs), filtered by [Quest.isScheduledOn].
 * The automatic [PlanningQuest] is not part of this; it is added on top for today only.
 */
class UserQuestSource(
    private val allQuests: suspend () -> List<Quest>,
) : QuestSource {
    override suspend fun questsFor(gameDate: LocalDate): List<Quest> =
        allQuests().filter { it.isScheduledOn(gameDate) }
}

sealed interface Verification {
    data object Approved : Verification
    data class Rejected(val reason: String) : Verification
}

/** Decides whether a check counts. Later: photo + AI judgement. */
interface CompletionVerifier {
    suspend fun verify(quest: Quest, gameDate: LocalDate): Verification
}

/** v1: self-report — every check is accepted. */
object ManualCheckVerifier : CompletionVerifier {
    override suspend fun verify(quest: Quest, gameDate: LocalDate): Verification = Verification.Approved
}
