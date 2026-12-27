package com.ahamviraj.whatsapp.core.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WaviDatabaseMigrationTest {

    private lateinit var context: Context
    private val databaseNames = mutableListOf<String>()
    private val openDatabases = mutableListOf<WaviDatabase>()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    @After
    fun tearDown() {
        openDatabases.forEach { runCatching { it.close() } }
        openDatabases.clear()
        databaseNames.forEach { context.deleteDatabase(it) }
        databaseNames.clear()
    }

    @Test
    fun migration1To4() {
        val dbName = createLegacyDatabase(version = 1) { db ->
            insertBaseChat(db, id = "chat-1", name = "Alice")
            insertBaseMessage(db, id = "message-1", chatId = "chat-1", body = "Hello")
        }

        val database = openCurrentDatabase(dbName)

        runBlocking {
            val chats = database.chatDao().getAll()
            assertEquals(1, chats.size)
            val chat = chats.single()
            assertEquals("chat-1", chat.id)
            assertEquals("Alice", chat.name)
            assertEquals(false, chat.isGroup)
            assertEquals(3, chat.unreadCount)
            assertEquals(1_700_000_000_000L, chat.timestamp)
            assertEquals(false, chat.archived)
            assertEquals(true, chat.pinned)
            assertEquals("Hello", chat.lastMessageText)
            assertEquals(1_700_000_001_000L, chat.lastMessageTimestamp)
            assertEquals(false, chat.lastMessageFromMe)
            assertEquals(1_700_000_002_000L, chat.updatedAt)
            assertEquals("", chat.avatarUrl)
            assertEquals("", chat.avatarFullUrl)
            assertEquals("", chat.phoneNumber)
            assertEquals("", chat.about)

            val messages = database.messageDao().getForChat("chat-1")
            assertEquals(1, messages.size)
            val message = messages.single()
            assertEquals("message-1", message.id)
            assertEquals("chat-1", message.chatId)
            assertEquals(false, message.fromMe)
            assertEquals(1_700_000_001_000L, message.timestamp)
            assertEquals("text", message.type)
            assertEquals("Hello", message.body)
            assertEquals("chat-1", message.senderId)
            assertEquals(false, message.isForwarded)
            assertEquals(2, message.ack)
            assertEquals(1_700_000_002_000L, message.updatedAt)
            assertEquals("", message.caption)
            assertEquals("", message.thumbnail)
            assertEquals("", message.mimeType)
            assertEquals(0, message.mediaWidth)
            assertEquals(0, message.mediaHeight)
            assertEquals(0, message.mediaDuration)
            assertEquals("", message.fileName)
            assertEquals(0L, message.mediaSize)
            assertEquals("", message.reactions)

            val status = sampleStatus(id = "status-1")
            database.statusDao().upsertAll(listOf(status))
            assertEquals(listOf(status), database.statusDao().getAll())
        }
    }

    @Test
    fun migration2To4() {
        val dbName = createLegacyDatabase(version = 2) { db ->
            insertBaseChat(db, id = "chat-2", name = "Bob")
            insertBaseMessage(db, id = "message-2", chatId = "chat-2", body = "From v2")
        }

        val database = openCurrentDatabase(dbName)

        runBlocking {
            val chat = database.chatDao().get("chat-2")!!
            assertEquals("Bob", chat.name)
            assertEquals(3, chat.unreadCount)
            assertEquals("", chat.avatarUrl)
            assertEquals("", chat.avatarFullUrl)
            assertEquals("", chat.phoneNumber)
            assertEquals("", chat.about)

            val message = database.messageDao().getForChat("chat-2").single()
            assertEquals("From v2", message.body)
            assertEquals("", message.caption)
            assertEquals("", message.thumbnail)
            assertEquals("", message.mimeType)
            assertEquals(0, message.mediaWidth)
            assertEquals(0, message.mediaHeight)
            assertEquals(0, message.mediaDuration)
            assertEquals("", message.fileName)
            assertEquals(0L, message.mediaSize)
            assertEquals("", message.reactions)

            val status = sampleStatus(id = "status-2")
            database.statusDao().upsertAll(listOf(status))
            assertEquals(listOf(status), database.statusDao().getAll())
        }
    }

    @Test
    fun migration3To4() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Chat(db, id = "chat-3", name = "Carol", avatarUrl = "legacy-avatar.png")
            insertV3Message(db, id = "message-3", chatId = "chat-3")
        }

        val database = openCurrentDatabase(dbName)

        runBlocking {
            val chat = database.chatDao().get("chat-3")!!
            assertEquals("Carol", chat.name)
            assertEquals("legacy-avatar.png", chat.avatarUrl)
            assertEquals("", chat.avatarFullUrl)
            assertEquals("", chat.phoneNumber)
            assertEquals("", chat.about)

            val message = database.messageDao().getForChat("chat-3").single()
            assertEquals("media caption", message.caption)
            assertEquals("thumb.jpg", message.thumbnail)
            assertEquals("image/jpeg", message.mimeType)
            assertEquals(640, message.mediaWidth)
            assertEquals(480, message.mediaHeight)
            assertEquals(12, message.mediaDuration)
            assertEquals("photo.jpg", message.fileName)
            assertEquals(4_096L, message.mediaSize)
            assertEquals("", message.reactions)

            val status = sampleStatus(id = "status-3")
            database.statusDao().upsertAll(listOf(status))
            assertEquals(listOf(status), database.statusDao().getAll())
        }
    }

    @Test
    fun migration2To3() {
        val dbName = createLegacyDatabase(version = 2) { db ->
            insertBaseChat(db, id = "chat-2-3", name = "Dave")
            insertBaseMessage(db, id = "message-2-3", chatId = "chat-2-3", body = "Kept")
        }

        val helper = openLegacySupportDatabase(dbName, version = 2)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_2_3.migrate(db)

            db.query("SELECT name, avatarUrl FROM chats WHERE id = 'chat-2-3'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Dave", cursor.getString(0))
                assertEquals("", cursor.getString(1))
            }
            db.query("SELECT body FROM messages WHERE id = 'message-2-3'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Kept", cursor.getString(0))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration3To4Direct() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Chat(db, id = "chat-3-4", name = "Erin", avatarUrl = "stays.png")
            insertV3Message(db, id = "message-3-4", chatId = "chat-3-4")
        }

        val helper = openLegacySupportDatabase(dbName, version = 3)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_3_4.migrate(db)

            db.query("SELECT avatarUrl, phoneNumber, about FROM chats WHERE id = 'chat-3-4'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("stays.png", cursor.getString(0))
                assertEquals("", cursor.getString(1))
                assertEquals("", cursor.getString(2))
            }

            db.execSQL(
                "INSERT INTO statuses (id, name, phoneNumber, about, avatarUrl, latestTimestamp, unviewedCount, itemsJson, updatedAt) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("status-direct", "Frank", "15550001", "Available", "", 1_700_000_005_000L, 4, "[]", 1_700_000_006_000L)
            )
            db.query("SELECT name, unviewedCount, itemsJson FROM statuses WHERE id = 'status-direct'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Frank", cursor.getString(0))
                assertEquals(4, cursor.getInt(1))
                assertEquals("[]", cursor.getString(2))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration4To5AddsReactionsColumnWithEmptyDefault() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Message(db, id = "message-4-5", chatId = "chat-4-5")
        }

        val helper = openLegacySupportDatabase(dbName, version = 4)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_4_5.migrate(db)

            db.query("SELECT reactions FROM messages WHERE id = 'message-4-5'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("", cursor.getString(0))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration5To6AddsAvatarFullUrlColumnWithEmptyDefault() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Chat(db, id = "chat-5-6", name = "Grace", avatarUrl = "preview.png")
        }

        val helper = openLegacySupportDatabase(dbName, version = 5)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_5_6.migrate(db)

            db.query("SELECT avatarUrl, avatarFullUrl FROM chats WHERE id = 'chat-5-6'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("preview.png", cursor.getString(0))
                assertEquals("", cursor.getString(1))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration6To7AddsChannelAndCommunityFlagsDefaultingToFalse() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Chat(db, id = "chat-6-7", name = "Heidi", avatarUrl = "preview.png")
        }

        val helper = openLegacySupportDatabase(dbName, version = 6)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_6_7.migrate(db)

            db.query(
                "SELECT isChannel, isCommunity FROM chats WHERE id = 'chat-6-7'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(0, cursor.getInt(1))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration7To8CreatesCallsTable() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Chat(db, id = "chat-7-8", name = "Ivan", avatarUrl = "preview.png")
        }

        val helper = openLegacySupportDatabase(dbName, version = 7)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_7_8.migrate(db)

            db.execSQL(
                "INSERT INTO calls (id, chatId, chatName, isGroup, outgoing, isVideo, " +
                    "outcome, durationSeconds, timestamp, updatedAt) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(
                    "call-1", "chat-7-8", "Ivan", 0, 1, 1,
                    "Completed", 42, 1_700_000_000_000L, 1_700_000_005_000L
                )
            )
            db.query(
                "SELECT chatName, isVideo, outcome, durationSeconds FROM calls WHERE id = 'call-1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Ivan", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
                assertEquals("Completed", cursor.getString(2))
                assertEquals(42, cursor.getInt(3))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration8To9AddsChatListTableAndChatColumns() {
        val dbName = createLegacyDatabase(version = 3) { db ->
            insertV3Chat(db, id = "chat-8-9", name = "Judy", avatarUrl = "preview.png")
        }

        val helper = openLegacySupportDatabase(dbName, version = 8)
        try {
            val db = helper.writableDatabase
            WaviDatabase.MIGRATION_8_9.migrate(db)

            db.query(
                "SELECT labels, isFavorite FROM chats WHERE id = 'chat-8-9'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("", cursor.getString(0))
                assertEquals(0, cursor.getInt(1))
            }
            db.execSQL(
                "INSERT INTO chat_lists (id, name, colorIndex, count, chatCount, " +
                    "orderIndex, isActive, type, isImmutable, updatedAt) " +
                    "VALUES ('6', 'Friends', 1, 2, 3, 6, 1, 5, 0, 1700000000000)"
            )
            db.query(
                "SELECT name, type, isActive FROM chat_lists WHERE id = '6'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Friends", cursor.getString(0))
                assertEquals(5, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun openLegacyDatabaseAtVersion9_preservesChatsAndSupportsChatLists() {
        val dbName = createLegacyDatabase(version = 1) { db ->
            insertBaseChat(db, id = "chat-1-9", name = "Alice")
        }

        val database = openCurrentDatabase(dbName)

        runBlocking {
            val chat = database.chatDao().get("chat-1-9")!!
            assertEquals("Alice", chat.name)
            assertEquals("", chat.labels)
            assertEquals(false, chat.isFavorite)

            val lists = listOf(
                ChatListEntity(
                    id = "2",
                    name = "Favorites",
                    orderIndex = 1,
                    type = 3,
                    isImmutable = true
                ),
                ChatListEntity(
                    id = "6",
                    name = "Friends",
                    orderIndex = 6,
                    type = 5
                )
            )
            database.chatListDao().upsertAll(lists)
            assertEquals(listOf("2", "6"), database.chatListDao().getAll().map { it.id })
            database.chatListDao().clear()
            assertTrue(database.chatListDao().getAll().isEmpty())
        }
    }

    private fun sampleStatus(id: String): StatusEntity = StatusEntity(
        id = id,
        name = "Status $id",
        phoneNumber = "15551234567",
        about = "Available",
        avatarUrl = "https://example.test/avatar.png",
        latestTimestamp = 1_700_000_010_000L,
        unviewedCount = 2,
        itemsJson = """[{"type":"text","body":"Hi"}]""",
        updatedAt = 1_700_000_020_000L
    )

    private fun openCurrentDatabase(dbName: String): WaviDatabase {
        val database = Room.databaseBuilder(
            context,
            WaviDatabase::class.java,
            dbName
        )
            .addMigrations(*WaviDatabase.MIGRATIONS_1_9)
            .allowMainThreadQueries()
            .build()
        openDatabases += database
        return database
    }

    private fun openLegacySupportDatabase(
        dbName: String,
        version: Int
    ): SupportSQLiteOpenHelper =
        FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )

    private fun createLegacyDatabase(
        version: Int,
        seed: (SQLiteDatabase) -> Unit
    ): String {
        val dbName = "m-$version-${UUID.randomUUID().toString().take(8)}.db"
        databaseNames += dbName
        context.getDatabasePath(dbName).parentFile?.mkdirs()
        val db = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        try {
            db.beginTransaction()
            try {
                when (version) {
                    1 -> {
                        createChatsV1(db)
                        createMessagesV1(db)
                    }
                    2 -> {
                        createChatsV1(db)
                        createMessagesV2(db)
                    }
                    3 -> {
                        createChatsV3(db)
                        createMessagesV2(db)
                    }
                    else -> error("Unsupported legacy version: $version")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '${identityHashFor(version)}')"
                )
                seed(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            db.version = version
        } finally {
            db.close()
        }
        return dbName
    }

    private fun identityHashFor(version: Int): String = when (version) {
        1 -> "51e5dd7ad0fed86b56ee7dcfca08ec5d"
        2 -> "b844cb937aba0e6062ea311f4cb8f275"
        3 -> "6853c3cd371d76c796fcca3d0885ef94"
        else -> error("Unsupported legacy version: $version")
    }

    private fun createChatsV1(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `chats` (" +
                "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `isGroup` INTEGER NOT NULL, " +
                "`unreadCount` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, " +
                "`archived` INTEGER NOT NULL, `pinned` INTEGER NOT NULL, " +
                "`lastMessageText` TEXT NOT NULL, `lastMessageTimestamp` INTEGER NOT NULL, " +
                "`lastMessageFromMe` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))"
        )
    }

    private fun createChatsV3(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `chats` (" +
                "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `isGroup` INTEGER NOT NULL, " +
                "`unreadCount` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, " +
                "`archived` INTEGER NOT NULL, `pinned` INTEGER NOT NULL, " +
                "`lastMessageText` TEXT NOT NULL, `lastMessageTimestamp` INTEGER NOT NULL, " +
                "`lastMessageFromMe` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "`avatarUrl` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))"
        )
    }

    private fun createMessagesV1(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `messages` (" +
                "`id` TEXT NOT NULL, `chatId` TEXT NOT NULL, `fromMe` INTEGER NOT NULL, " +
                "`timestamp` INTEGER NOT NULL, `type` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                "`senderId` TEXT NOT NULL, `isForwarded` INTEGER NOT NULL, " +
                "`ack` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        createMessageIndices(db)
    }

    private fun createMessagesV2(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `messages` (" +
                "`id` TEXT NOT NULL, `chatId` TEXT NOT NULL, `fromMe` INTEGER NOT NULL, " +
                "`timestamp` INTEGER NOT NULL, `type` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                "`senderId` TEXT NOT NULL, `isForwarded` INTEGER NOT NULL, " +
                "`ack` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "`caption` TEXT NOT NULL DEFAULT '', `thumbnail` TEXT NOT NULL DEFAULT '', " +
                "`mimeType` TEXT NOT NULL DEFAULT '', `mediaWidth` INTEGER NOT NULL DEFAULT 0, " +
                "`mediaHeight` INTEGER NOT NULL DEFAULT 0, `mediaDuration` INTEGER NOT NULL DEFAULT 0, " +
                "`fileName` TEXT NOT NULL DEFAULT '', `mediaSize` INTEGER NOT NULL DEFAULT 0, " +
                "PRIMARY KEY(`id`))"
        )
        createMessageIndices(db)
    }

    private fun createMessageIndices(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_chatId` ON `messages` (`chatId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_timestamp` ON `messages` (`timestamp`)")
    }

    private fun insertBaseChat(db: SQLiteDatabase, id: String, name: String) {
        db.execSQL(
            "INSERT INTO chats (id, name, isGroup, unreadCount, timestamp, archived, pinned, " +
                "lastMessageText, lastMessageTimestamp, lastMessageFromMe, updatedAt) " +
                "VALUES (?, ?, 0, 3, 1700000000000, 0, 1, 'Hello', 1700000001000, 0, 1700000002000)",
            arrayOf(id, name)
        )
    }

    private fun insertV3Chat(
        db: SQLiteDatabase,
        id: String,
        name: String,
        avatarUrl: String
    ) {
        db.execSQL(
            "INSERT INTO chats (id, name, isGroup, unreadCount, timestamp, archived, pinned, " +
                "lastMessageText, lastMessageTimestamp, lastMessageFromMe, updatedAt, avatarUrl) " +
                "VALUES (?, ?, 0, 3, 1700000000000, 0, 1, 'Hello', 1700000001000, 0, 1700000002000, ?)",
            arrayOf(id, name, avatarUrl)
        )
    }

    private fun insertBaseMessage(
        db: SQLiteDatabase,
        id: String,
        chatId: String,
        body: String
    ) {
        db.execSQL(
            "INSERT INTO messages (id, chatId, fromMe, timestamp, type, body, senderId, " +
                "isForwarded, ack, updatedAt) " +
                "VALUES (?, ?, 0, 1700000001000, 'text', ?, ?, 0, 2, 1700000002000)",
            arrayOf(id, chatId, body, chatId)
        )
    }

    private fun insertV3Message(db: SQLiteDatabase, id: String, chatId: String) {
        db.execSQL(
            "INSERT INTO messages (id, chatId, fromMe, timestamp, type, body, senderId, " +
                "isForwarded, ack, updatedAt, caption, thumbnail, mimeType, mediaWidth, " +
                "mediaHeight, mediaDuration, fileName, mediaSize) " +
                "VALUES (?, ?, 0, 1700000001000, 'image', 'photo', ?, 0, 2, 1700000002000, " +
                "'media caption', 'thumb.jpg', 'image/jpeg', 640, 480, 12, 'photo.jpg', 4096)",
            arrayOf(id, chatId, chatId)
        )
    }
}

