package com.example.blufi.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

const val LOCAL_USER_ROW_ID = "local_user"

@Entity
data class UserEntity(
    @PrimaryKey val id: String = LOCAL_USER_ROW_ID,
    val name: String,
    val userId: String,
    val profilePic: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
