package io.github.dydgh2011.quest.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert

@Dao
interface GameDao {
    @Query("SELECT * FROM quests ORDER BY id")
    suspend fun quests(): List<QuestEntity>

    @Query("SELECT * FROM quests WHERE id = :id")
    suspend fun quest(id: Long): QuestEntity?

    @Insert
    suspend fun insertQuest(quest: QuestEntity): Long

    @Update
    suspend fun updateQuest(quest: QuestEntity)

    @Query("DELETE FROM quests WHERE id = :id")
    suspend fun deleteQuest(id: Long)

    @Query("SELECT * FROM completions WHERE epochDay = :epochDay")
    suspend fun completions(epochDay: Long): List<CompletionEntity>

    @Upsert
    suspend fun upsertCompletion(completion: CompletionEntity)

    @Query("DELETE FROM completions WHERE epochDay = :epochDay AND questId = :questId")
    suspend fun deleteCompletion(epochDay: Long, questId: Long)

    @Query("SELECT * FROM days WHERE epochDay = :epochDay")
    suspend fun day(epochDay: Long): DayEntity?

    @Upsert
    suspend fun upsertDay(day: DayEntity)

    /** All completions in a range of game days (for the history charts). */
    @Query("SELECT * FROM completions WHERE epochDay BETWEEN :from AND :to")
    suspend fun completionsBetween(from: Long, to: Long): List<CompletionEntity>

    /** Days whose all-clear bonus is currently paid, in a range (for the XP chart). */
    @Query("SELECT epochDay FROM days WHERE epochDay BETWEEN :from AND :to AND bonusGranted = 1")
    suspend fun bonusDaysBetween(from: Long, to: Long): List<Long>

    /** Closed days (history) in a range, oldest first. */
    @Query("SELECT * FROM days WHERE epochDay BETWEEN :from AND :to AND result IS NOT NULL ORDER BY epochDay")
    suspend fun closedDays(from: Long, to: Long): List<DayEntity>

    @Query("SELECT * FROM character WHERE id = 0")
    suspend fun character(): CharacterEntity?

    @Upsert
    suspend fun upsertCharacter(character: CharacterEntity)

    @Query("SELECT * FROM stats")
    suspend fun stats(): List<StatEntity>

    @Upsert
    suspend fun upsertStats(stats: List<StatEntity>)
}
