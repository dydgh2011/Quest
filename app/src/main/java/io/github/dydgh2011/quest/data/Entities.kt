package io.github.dydgh2011.quest.data

import androidx.room.Entity
import androidx.room.PrimaryKey

// Room tables. Dates are stored as epoch days (LocalDate.toEpochDay) and enums by name,
// so adding a Stat (e.g. CHA) needs no migration.

@Entity(tableName = "quests")
data class QuestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val stat: String,
    val difficulty: String,
    /** "REPEATING" or "ONE_TIME". */
    val type: String,
    /** Bit 0 = Monday … bit 6 = Sunday. Only for REPEATING. */
    val repeatDaysMask: Int,
    /** REPEATING: first day it counts. ONE_TIME: the day it first shows. */
    val startEpochDay: Long,
    /** ONE_TIME only: game day it was checked, null while open. */
    val doneOnEpochDay: Long?,
)

@Entity(tableName = "completions", primaryKeys = ["epochDay", "questId"])
data class CompletionEntity(
    val epochDay: Long,
    val questId: Long,
    val stat: String,
    val difficulty: String,
)

@Entity(tableName = "days")
data class DayEntity(
    @PrimaryKey val epochDay: Long,
    val bonusGranted: Boolean,
    val planningQuestAdded: Boolean,
    /** Filled when the day is closed; null = not closed yet (today or later). */
    val result: String?,
    val completedCount: Int?,
    val scheduledCount: Int?,
)

/** Single row (id = 0). */
@Entity(tableName = "character")
data class CharacterEntity(
    @PrimaryKey val id: Int = 0,
    val totalXp: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val lastClosedEpochDay: Long?,
)

/** One row per stat, so new stats are just new rows. */
@Entity(tableName = "stats")
data class StatEntity(
    @PrimaryKey val stat: String,
    val value: Int,
)
