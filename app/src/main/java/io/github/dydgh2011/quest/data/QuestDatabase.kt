package io.github.dydgh2011.quest.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [QuestEntity::class, CompletionEntity::class, DayEntity::class, CharacterEntity::class, StatEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class QuestDatabase : RoomDatabase() {
    abstract fun dao(): GameDao

    companion object {
        /** Table names observed for change notifications (UI refresh). */
        val ALL_TABLES = arrayOf("quests", "completions", "days", "character", "stats")

        fun create(context: Context): QuestDatabase =
            Room.databaseBuilder(context.applicationContext, QuestDatabase::class.java, "quest.db").build()
    }
}
