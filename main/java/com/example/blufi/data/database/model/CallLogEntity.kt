package com.example.blufi.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class CallLogEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val threadTitle: String,
    val participantNames: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationSec: Int
)
