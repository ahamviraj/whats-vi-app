package com.ahamviraj.whatsapp.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ChatEntity::class, MessageEntity::class],
    version = 2,
    exportSchema = true
)
abstract class WaviDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile
        private var instance: WaviDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN caption TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN thumbnail TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN mimeType TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN mediaWidth INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN mediaHeight INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN mediaDuration INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN fileName TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN mediaSize INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun get(context: Context): WaviDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaviDatabase::class.java,
                    "wavi.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
