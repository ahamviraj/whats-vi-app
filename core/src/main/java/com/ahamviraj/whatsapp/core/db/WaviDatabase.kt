package com.ahamviraj.whatsapp.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        StatusEntity::class,
        CallEntity::class,
        ChatListEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class WaviDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun statusDao(): StatusDao
    abstract fun callDao(): CallDao
    abstract fun chatListDao(): ChatListDao

    companion object {
        @Volatile
        private var instance: WaviDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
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

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN avatarUrl TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN about TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `statuses` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `about` TEXT NOT NULL,
                        `avatarUrl` TEXT NOT NULL,
                        `latestTimestamp` INTEGER NOT NULL,
                        `unviewedCount` INTEGER NOT NULL,
                        `itemsJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN reactions TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN avatarFullUrl TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN isChannel INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN isCommunity INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        internal val MIGRATIONS_1_4 = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        internal val MIGRATIONS_1_5 = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5
        )

        internal val MIGRATIONS_1_6 = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6
        )

        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calls` (
                        `id` TEXT NOT NULL,
                        `chatId` TEXT NOT NULL,
                        `chatName` TEXT NOT NULL,
                        `isGroup` INTEGER NOT NULL,
                        `outgoing` INTEGER NOT NULL,
                        `isVideo` INTEGER NOT NULL,
                        `outcome` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATIONS_1_7 = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7
        )

        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN labels TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE chats ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_lists` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorIndex` INTEGER NOT NULL,
                        `count` INTEGER NOT NULL,
                        `chatCount` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `type` INTEGER NOT NULL,
                        `isImmutable` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATIONS_1_8 = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8
        )

        internal val MIGRATIONS_1_9 = MIGRATIONS_1_8 + MIGRATION_8_9

        fun get(context: Context): WaviDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaviDatabase::class.java,
                    "wavi.db"
                )
                    .addMigrations(*MIGRATIONS_1_9)
                    .build()
                    .also { instance = it }
            }
    }
}
