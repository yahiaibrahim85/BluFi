package com.example.blufi.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.blufi.data.model.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM MessageEntity WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM MessageEntity WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Query(
        """
        SELECT * FROM MessageEntity
        WHERE chatId = :chatId
          AND isMine = 1
          AND status = 'PENDING'
          AND timestamp > :remoteLastSeen
        ORDER BY timestamp ASC
        LIMIT :limit
        """
    )
    suspend fun getPendingOutgoingMessagesAfter(chatId: String, remoteLastSeen: Long, limit: Int = 64): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE MessageEntity SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("UPDATE MessageEntity SET status = :status, seenBy = :seenBy WHERE id = :messageId")
    suspend fun updateSeenBy(messageId: String, status: String, seenBy: String)

    @Query("UPDATE MessageEntity SET pollVotes = :pollVotes WHERE id = :messageId")
    suspend fun updatePollVotes(messageId: String, pollVotes: String)

    @Query("UPDATE MessageEntity SET mediaUrl = :mediaUrl, mediaSize = :mediaSize WHERE id = :messageId")
    suspend fun updateMessageMedia(messageId: String, mediaUrl: String, mediaSize: Long)

    @Query("DELETE FROM MessageEntity WHERE chatId = :chatId")
    suspend fun deleteChatMessages(chatId: String)
}
