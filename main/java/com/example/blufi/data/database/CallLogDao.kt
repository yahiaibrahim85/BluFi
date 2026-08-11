package com.example.blufi.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.blufi.data.model.CallLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CallLogDao {
    @Query("SELECT * FROM CallLogEntity ORDER BY startedAt DESC")
    fun getAllCalls(): Flow<List<CallLogEntity>>

    @Query("SELECT * FROM CallLogEntity WHERE threadId = :threadId ORDER BY startedAt DESC")
    fun getCallsForThread(threadId: String): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(call: CallLogEntity)
}
