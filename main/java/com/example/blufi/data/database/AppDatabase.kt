package com.example.blufi.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.blufi.data.dao.CallLogDao
import com.example.blufi.data.dao.ContactDao
import com.example.blufi.data.dao.GroupDao
import com.example.blufi.data.dao.MessageDao
import com.example.blufi.data.dao.UserDao
import com.example.blufi.data.model.CallLogEntity
import com.example.blufi.data.model.ContactEntity
import com.example.blufi.data.model.GroupEntity
import com.example.blufi.data.model.MessageEntity
import com.example.blufi.data.model.UserEntity

@Database(
    entities = [UserEntity::class, ContactEntity::class, MessageEntity::class, GroupEntity::class, CallLogEntity::class],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun callLogDao(): CallLogDao
    abstract fun userDao(): UserDao
    abstract fun contactDao(): ContactDao
    abstract fun messageDao(): MessageDao
    abstract fun groupDao(): GroupDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "blufi_local_db"
                )
                    .addMigrations(MIGRATION_4_5)
                    .addMigrations(MIGRATION_5_6)
                    .addMigrations(MIGRATION_6_7)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE ContactEntity ADD COLUMN endpointHost TEXT")
                database.execSQL("ALTER TABLE ContactEntity ADD COLUMN endpointPort INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE ContactEntity ADD COLUMN endpointHosts TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE ContactEntity ADD COLUMN bluetoothAddress TEXT")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE ContactEntity ADD COLUMN publicKey TEXT")
            }
        }
    }
}
