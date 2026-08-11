package com.example.blufi.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestamp: Long,
    val status: String,
    val isMine: Boolean,
    val type: String = "text",
    val mediaUrl: String? = null,
    val mediaName: String? = null,
    val mediaSize: Long = 0,
    val replyToId: String? = null,
    val seenBy: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val pollOptions: String = "",
    val pollVotes: String = ""
)
