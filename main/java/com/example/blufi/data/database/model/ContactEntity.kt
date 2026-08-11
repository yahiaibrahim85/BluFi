package com.example.blufi.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class ContactEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val customName: String? = null,
    val transportLabel: String = "Bluetooth",
    val isNearby: Boolean = true,
    val endpointHost: String? = null,
    val endpointPort: Int = 0,
    val endpointHosts: String = "",
    val bluetoothAddress: String? = null,
    val publicKey: String? = null,
    val profilePic: String? = null,
    val lastMsg: String = "",
    val lastMsgTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val isBlocked: Boolean = false
)
