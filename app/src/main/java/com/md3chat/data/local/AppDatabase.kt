package com.md3chat.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.md3chat.data.local.dao.ChatSessionDao
import com.md3chat.data.local.dao.MessageDao
import com.md3chat.data.local.entity.ChatSessionEntity
import com.md3chat.data.local.entity.MessageEntity

@Database(
    entities = [ChatSessionEntity::class, MessageEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun messageDao(): MessageDao

    companion object {
        private const val DATABASE_NAME = "md3chat.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
                .fallbackToDestructiveMigration()
                .build()
    }
}
