package com.pealsegram.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.pealsegram.app.data.local.dao.ArchiveDao
import com.pealsegram.app.data.local.dao.ChatDao
import com.pealsegram.app.data.local.dao.FolderDao
import com.pealsegram.app.data.local.dao.FontDao
import com.pealsegram.app.data.local.dao.LayoutDao
import com.pealsegram.app.data.local.dao.MessageDao
import com.pealsegram.app.data.local.dao.PluginDao
import com.pealsegram.app.data.local.dao.UserDao
import com.pealsegram.app.data.local.entity.ArchivedMessageEntity
import com.pealsegram.app.data.local.entity.ChatEntity
import com.pealsegram.app.data.local.entity.FolderEntity
import com.pealsegram.app.data.local.entity.FontEntity
import com.pealsegram.app.data.local.entity.LayoutEntity
import com.pealsegram.app.data.local.entity.MessageEntity
import com.pealsegram.app.data.local.entity.PluginEntity
import com.pealsegram.app.data.local.entity.UserEntity

@Database(
    entities = [
        UserEntity::class,
        ChatEntity::class,
        MessageEntity::class,
        FolderEntity::class,
        ArchivedMessageEntity::class,
        PluginEntity::class,
        FontEntity::class,
        LayoutEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PealseGramDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun folderDao(): FolderDao
    abstract fun archiveDao(): ArchiveDao
    abstract fun pluginDao(): PluginDao
    abstract fun fontDao(): FontDao
    abstract fun layoutDao(): LayoutDao

    companion object {
        @Volatile
        private var instance: PealseGramDatabase? = null

        fun get(context: Context): PealseGramDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                PealseGramDatabase::class.java,
                "pealsegram.db"
            )
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
