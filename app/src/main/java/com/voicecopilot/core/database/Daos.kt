package com.voicecopilot.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("UPDATE sessions SET summary = :summary WHERE id = :id")
    suspend fun updateSummary(id: Long, summary: String)

    @Query("UPDATE sessions SET endedAt = :endedAt WHERE id = :id")
    suspend fun markEnded(id: Long, endedAt: Long)

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<SessionEntity>>
}

@Dao
interface UtteranceDao {
    @Insert
    suspend fun insert(utterance: UtteranceEntity)

    @Query("SELECT * FROM utterances WHERE sessionId = :sessionId ORDER BY startMs")
    suspend fun forSession(sessionId: Long): List<UtteranceEntity>
}

@Dao
interface FactDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(fact: FactEntity)

    @Query("SELECT * FROM facts WHERE sessionId = :sessionId ORDER BY createdAt")
    suspend fun forSession(sessionId: Long): List<FactEntity>
}
