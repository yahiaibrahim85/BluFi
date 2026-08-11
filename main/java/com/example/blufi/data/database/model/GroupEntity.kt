package com.example.blufi.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val memberIds: String,
    val memberNames: String,
    val lastMsg: String = "",
    val lastMsgTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
