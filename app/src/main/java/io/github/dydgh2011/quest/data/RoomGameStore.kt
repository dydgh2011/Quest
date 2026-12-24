package io.github.dydgh2011.quest.data

import androidx.room.withTransaction
import io.github.dydgh2011.quest.domain.CharacterState
import io.github.dydgh2011.quest.domain.Completion
import io.github.dydgh2011.quest.domain.DayProgress
import io.github.dydgh2011.quest.domain.DayState
import io.github.dydgh2011.quest.domain.DaySummary
import io.github.dydgh2011.quest.domain.Difficulty
import io.github.dydgh2011.quest.domain.GameStore
import io.github.dydgh2011.quest.domain.Quest
import io.github.dydgh2011.quest.domain.QuestSchedule
import io.github.dydgh2011.quest.domain.Stat
import java.time.DayOfWeek
import java.time.LocalDate

/** [GameStore] backed by Room. Only translates between entities and domain models. */
class RoomGameStore(private val db: QuestDatabase) : GameStore {
    private val dao = db.dao()

    // withTransaction also serializes writers, so the widget and the app can't interleave a toggle.
    override suspend fun <T> transaction(block: suspend () -> T): T = db.withTransaction { block() }

    override suspend fun quests(): List<Quest> = dao.quests().map { it.toDomain() }
    override suspend fun quest(id: Long): Quest? = dao.quest(id)?.toDomain()
    override suspend fun insertQuest(quest: Quest): Long = dao.insertQuest(quest.toEntity())
    override suspend fun updateQuest(quest: Quest) = dao.updateQuest(quest.toEntity())
    override suspend fun deleteQuest(id: Long) = dao.deleteQuest(id)

    override suspend fun completions(date: LocalDate): List<Completion> =
        dao.completions(date.toEpochDay()).map {
            Completion(LocalDate.ofEpochDay(it.epochDay), it.questId, Stat.valueOf(it.stat), Difficulty.valueOf(it.difficulty))
        }

    override suspend fun addCompletion(completion: Completion) = dao.upsertCompletion(
        CompletionEntity(completion.date.toEpochDay(), completion.questId, completion.stat.name, completion.difficulty.name),
    )

    override suspend fun removeCompletion(date: LocalDate, questId: Long) =
        dao.deleteCompletion(date.toEpochDay(), questId)

    override suspend fun dayState(date: LocalDate): DayState =
        dao.day(date.toEpochDay())?.toDomain() ?: DayState(date)

    override suspend fun saveDayState(state: DayState) = dao.upsertDay(
        DayEntity(
            epochDay = state.date.toEpochDay(),
            bonusGranted = state.bonusGranted,
            planningQuestAdded = state.planningQuestAdded,
            result = state.summary?.result?.name,
            completedCount = state.summary?.progress?.completed,
            scheduledCount = state.summary?.progress?.scheduled,
        ),
    )

    override suspend fun character(): CharacterState {
        val row = dao.character()
        val stats = dao.stats().associate { it.stat to it.value }
        return CharacterState(
            totalXp = row?.totalXp ?: 0,
            stats = Stat.entries.associateWith { stats[it.name] ?: 0 },
            currentStreak = row?.currentStreak ?: 0,
            bestStreak = row?.bestStreak ?: 0,
        )
    }

    override suspend fun saveCharacter(state: CharacterState) {
        val old = dao.character()
        dao.upsertCharacter(
            CharacterEntity(
                totalXp = state.totalXp,
                currentStreak = state.currentStreak,
                bestStreak = state.bestStreak,
                lastClosedEpochDay = old?.lastClosedEpochDay,
            ),
        )
        dao.upsertStats(state.stats.map { (stat, value) -> StatEntity(stat.name, value) })
    }

    override suspend fun lastClosedDate(): LocalDate? =
        dao.character()?.lastClosedEpochDay?.let(LocalDate::ofEpochDay)

    override suspend fun setLastClosedDate(date: LocalDate) {
        val old = dao.character() ?: CharacterEntity(totalXp = 0, currentStreak = 0, bestStreak = 0, lastClosedEpochDay = null)
        dao.upsertCharacter(old.copy(lastClosedEpochDay = date.toEpochDay()))
    }
}

internal fun DayEntity.toDomain(): DayState {
    val date = LocalDate.ofEpochDay(epochDay)
    val summary = if (result != null) {
        DaySummary(date, DayProgress(completedCount ?: 0, scheduledCount ?: 0))
    } else null
    return DayState(date, bonusGranted, planningQuestAdded, summary)
}

private fun QuestEntity.toDomain(): Quest {
    val schedule = when (type) {
        TYPE_ONE_TIME -> QuestSchedule.OneTime(
            date = LocalDate.ofEpochDay(startEpochDay),
            doneOn = doneOnEpochDay?.let(LocalDate::ofEpochDay),
        )
        else -> QuestSchedule.Repeating(
            days = DayOfWeek.entries.filter { repeatDaysMask and (1 shl it.ordinal) != 0 }.toSet(),
            startDate = LocalDate.ofEpochDay(startEpochDay),
        )
    }
    return Quest(id, name, Stat.valueOf(stat), Difficulty.valueOf(difficulty), schedule)
}

private fun Quest.toEntity(): QuestEntity = when (val s = schedule) {
    is QuestSchedule.Repeating -> QuestEntity(
        id = id, name = name, stat = stat.name, difficulty = difficulty.name,
        type = TYPE_REPEATING,
        repeatDaysMask = s.days.fold(0) { mask, d -> mask or (1 shl d.ordinal) },
        startEpochDay = s.startDate.toEpochDay(),
        doneOnEpochDay = null,
    )
    is QuestSchedule.OneTime -> QuestEntity(
        id = id, name = name, stat = stat.name, difficulty = difficulty.name,
        type = TYPE_ONE_TIME,
        repeatDaysMask = 0,
        startEpochDay = s.date.toEpochDay(),
        doneOnEpochDay = s.doneOn?.toEpochDay(),
    )
}

private const val TYPE_REPEATING = "REPEATING"
private const val TYPE_ONE_TIME = "ONE_TIME"
