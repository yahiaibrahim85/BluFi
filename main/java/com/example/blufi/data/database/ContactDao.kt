package com.example.blufi.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.blufi.data.model.ContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM ContactEntity ORDER BY lastMsgTime DESC")
    fun getAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT COUNT(*) FROM ContactEntity")
    suspend fun countContacts(): Int

    @Query("SELECT * FROM ContactEntity WHERE id = :contactId LIMIT 1")
    suspend fun getContactById(contactId: String): ContactEntity?

    @Query("SELECT * FROM ContactEntity WHERE userId = :userId LIMIT 1")
    suspend fun getContactByUserId(userId: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<ContactEntity>)

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Query("DELETE FROM ContactEntity WHERE id = :contactId")
    suspend fun deleteContact(contactId: String)
}
