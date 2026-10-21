package com.jakld.brainwave.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [NoteEntity::class, IdeaEntity::class, ThoughtEntity::class, TaskEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        // 2: thoughts.status / statusChangedAt (done or discarded thoughts).
        AutoMigration(from = 1, to = 2),
    ],
)
@TypeConverters(Converters::class)
abstract class BrainwaveDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao

    abstract fun ideas(): IdeaDao

    abstract fun tasks(): TaskDao

    companion object {
        fun create(context: Context): BrainwaveDatabase =
            Room.databaseBuilder(context, BrainwaveDatabase::class.java, "brainwave.db").build()

        fun inMemory(context: Context): BrainwaveDatabase =
            Room.inMemoryDatabaseBuilder(context, BrainwaveDatabase::class.java).allowMainThreadQueries().build()
    }
}
