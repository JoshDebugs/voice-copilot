package com.voicecopilot.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val summary: String = "",
)

@Entity(
    tableName = "utterances",
    indices = [Index("sessionId")],
)
data class UtteranceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val speaker: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val createdAt: Long,
)

@Entity(
    tableName = "facts",
    indices = [
        Index("sessionId"),
        Index(value = ["sessionId", "type", "content"], unique = true),
    ],
)
data class FactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val type: String,
    val content: String,
    val createdAt: Long,
)
