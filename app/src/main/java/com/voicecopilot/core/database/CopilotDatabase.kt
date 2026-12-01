package com.voicecopilot.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class, UtteranceEntity::class, FactEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class CopilotDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun utteranceDao(): UtteranceDao
    abstract fun factDao(): FactDao
}
