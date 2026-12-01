package com.voicecopilot.domain.memory

/**
 * Persistence boundary for conversation memory. Abstracted (not Room directly) so
 * the memory engine is a pure JVM unit under test with a fake implementation.
 */
interface MemoryRepository {
    suspend fun createSession(startedAt: Long): Long
    suspend fun addUtterance(sessionId: Long, turn: MemoryTurn, createdAt: Long)
    suspend fun updateSummary(sessionId: Long, summary: String)
    suspend fun addFact(sessionId: Long, fact: Fact, createdAt: Long)
    suspend fun endSession(sessionId: Long, endedAt: Long)
}
