package io.github.dydgh2011.quest.domain

import java.time.LocalDate

/** In-memory [GameStore] for tests. */
class FakeGameStore : GameStore {
    private var nextId = 1L
    val quests = linkedMapOf<Long, Quest>()
    val completions = mutableListOf<Completion>()
    val days = mutableMapOf<LocalDate, DayState>()
    var characterState = CharacterState()
    var lastClosed: LocalDate? = null
    /** Counts every write, to check that a no-op sync writes nothing. */
    var writes = 0

    override suspend fun <T> transaction(block: suspend () -> T): T = block()

    override suspend fun quests() = quests.values.toList()
    override suspend fun quest(id: Long) = quests[id]
    override suspend fun insertQuest(quest: Quest): Long {
        val id = nextId++
        quests[id] = quest.copy(id = id)
        writes++
        return id
    }
    override suspend fun updateQuest(quest: Quest) { quests[quest.id] = quest; writes++ }
    override suspend fun deleteQuest(id: Long) { quests.remove(id); writes++ }

    override suspend fun completions(date: LocalDate) = completions.filter { it.date == date }
    override suspend fun addCompletion(completion: Completion) { completions += completion; writes++ }
    override suspend fun removeCompletion(date: LocalDate, questId: Long) {
        completions.removeAll { it.date == date && it.questId == questId }
        writes++
    }

    override suspend fun dayState(date: LocalDate) = days[date] ?: DayState(date)
    override suspend fun saveDayState(state: DayState) { days[state.date] = state; writes++ }

    override suspend fun character() = characterState
    override suspend fun saveCharacter(state: CharacterState) { characterState = state; writes++ }

    override suspend fun lastClosedDate() = lastClosed
    override suspend fun setLastClosedDate(date: LocalDate) { lastClosed = date; writes++ }
}
