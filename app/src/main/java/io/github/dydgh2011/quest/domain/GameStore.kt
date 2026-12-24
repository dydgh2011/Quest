package io.github.dydgh2011.quest.domain

import java.time.LocalDate

/** A quest checked on a game day. The reward is copied in so un-checking refunds exactly what was paid. */
data class Completion(
    val date: LocalDate,
    val questId: Long,
    val stat: Stat,
    val difficulty: Difficulty,
)

/** Per-day bookkeeping. [summary] is filled in when the day is closed (= history entry). */
data class DayState(
    val date: LocalDate,
    val bonusGranted: Boolean = false,
    val planningQuestAdded: Boolean = false,
    val summary: DaySummary? = null,
)

/**
 * Everything [QuestGame] needs to read and write. The app implements it with Room
 * (data/RoomGameStore); tests use an in-memory fake. A server-synced store could replace it later.
 */
interface GameStore {
    /** Runs [block] atomically (all writes or none). */
    suspend fun <T> transaction(block: suspend () -> T): T

    suspend fun quests(): List<Quest>
    suspend fun quest(id: Long): Quest?
    /** Returns the new id. */
    suspend fun insertQuest(quest: Quest): Long
    suspend fun updateQuest(quest: Quest)
    suspend fun deleteQuest(id: Long)

    suspend fun completions(date: LocalDate): List<Completion>
    suspend fun addCompletion(completion: Completion)
    suspend fun removeCompletion(date: LocalDate, questId: Long)

    /** Returns a default (empty) state for days never touched. */
    suspend fun dayState(date: LocalDate): DayState
    suspend fun saveDayState(state: DayState)

    suspend fun character(): CharacterState
    suspend fun saveCharacter(state: CharacterState)

    /** Null on first launch. */
    suspend fun lastClosedDate(): LocalDate?
    suspend fun setLastClosedDate(date: LocalDate)
}
