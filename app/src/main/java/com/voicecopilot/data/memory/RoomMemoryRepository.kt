package com.voicecopilot.data.memory

import com.voicecopilot.core.database.FactDao
import com.voicecopilot.core.database.FactEntity
import com.voicecopilot.core.database.SessionDao
import com.voicecopilot.core.database.SessionEntity
import com.voicecopilot.core.database.UtteranceDao
import com.voicecopilot.core.database.UtteranceEntity
import com.voicecopilot.domain.memory.Fact
import com.voicecopilot.domain.memory.MemoryRepository
import com.voicecopilot.domain.memory.MemoryTurn
import javax.inject.Inject

class RoomMemoryRepository @Inject constructor(
    private val sessionDao: SessionDao,
    private val utteranceDao: UtteranceDao,
    private val factDao: FactDao,
) : MemoryRepository {

    override suspend fun createSession(startedAt: Long): Long =
        sessionDao.insert(SessionEntity(startedAt = startedAt))

    override suspend fun addUtterance(sessionId: Long, turn: MemoryTurn, createdAt: Long) {
        utteranceDao.insert(
            UtteranceEntity(
                sessionId = sessionId,
                speaker = turn.speaker,
                text = turn.text,
                startMs = turn.atMs,
                endMs = turn.atMs,
                createdAt = createdAt,
            ),
        )
    }

    override suspend fun updateSummary(sessionId: Long, summary: String) =
        sessionDao.updateSummary(sessionId, summary)

    override suspend fun addFact(sessionId: Long, fact: Fact, createdAt: Long) {
        factDao.insert(
            FactEntity(
                sessionId = sessionId,
                type = fact.type.name,
                content = fact.content,
                createdAt = createdAt,
            ),
        )
    }

    override suspend fun endSession(sessionId: Long, endedAt: Long) =
        sessionDao.markEnded(sessionId, endedAt)
}
