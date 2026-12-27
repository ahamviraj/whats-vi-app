package com.ahamviraj.whatsapp.ui

import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.ChatListEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatListFiltersTest {

    private fun chat(
        id: String,
        unread: Int = 0,
        archived: Boolean = false,
        isGroup: Boolean = false,
        isCommunity: Boolean = false,
        isChannel: Boolean = false,
        labels: String = "",
        isFavorite: Boolean = false
    ) = ChatEntity(
        id = id,
        name = id,
        isGroup = isGroup,
        unreadCount = unread,
        timestamp = 0L,
        archived = archived,
        pinned = false,
        lastMessageText = "",
        lastMessageTimestamp = 0L,
        lastMessageFromMe = false,
        updatedAt = 0L,
        isChannel = isChannel,
        isCommunity = isCommunity,
        labels = labels,
        isFavorite = isFavorite
    )

    private val lists = listOf(
        ChatListEntity(id = "1", name = "Unread", orderIndex = 2, type = 1),
        ChatListEntity(id = "2", name = "Favorites", orderIndex = 1, type = 3),
        ChatListEntity(id = "3", name = "Groups", orderIndex = 3, type = 2),
        ChatListEntity(id = "4", name = "Communities", orderIndex = 0, type = 6),
        ChatListEntity(id = "6", name = "Friends", colorIndex = 1, orderIndex = 6, type = 5),
        ChatListEntity(id = "10", name = "Other", orderIndex = 10, type = 5)
    )

    private val chats = listOf(
        chat("a@c.us", unread = 2, labels = "6", isFavorite = true),
        chat("b@c.us", archived = true, labels = "6,2"),
        chat("c@c.us", unread = 1),
        chat("g1@g.us", isGroup = true, unread = 3),
        chat("p1@g.us", isGroup = true, isCommunity = true),
        chat("news@newsletter", isChannel = true, unread = 5),
        chat("d@c.us", labels = "x")
    )

    @Test
    fun buildFilters_ordersByAccountOrderAndExcludesInactive() {
        val filters = buildChatListFilters(lists + ChatListEntity(
            id = "x",
            name = "Inactive",
            orderIndex = 0,
            type = 5,
            isActive = false
        ), chats)

        assertEquals(
            listOf("All", "Communities", "Favorites", "Unread", "Groups", "Friends", "Other", "Archived"),
            filters.map { it.label }
        )
        assertEquals(4, filters.first { it.key == FILTER_ALL }.count)
        assertEquals(2, filters.first { it.label == "Friends" }.count)
        assertEquals(1, filters.first { it.label == "Communities" }.count)
        assertEquals(1, filters.first { it.label == "Archived" }.count)
        assertFalse(filters.any { it.label == "Unread" && it.key == FILTER_FALLBACK_UNREAD })
        assertFalse(filters.any { it.label == "Inactive" })
    }

    @Test
    fun filter_predefinedTypesMatchChatFlags() {
        assertEquals(
            listOf("a@c.us", "b@c.us"),
            filterChatsForFilter(chats, lists, chatListFilterKey("6")).map { it.id }
        )
        assertEquals(
            listOf("a@c.us", "b@c.us"),
            filterChatsForFilter(chats, lists, chatListFilterKey("2")).map { it.id }
        )
        assertEquals(
            listOf("a@c.us", "c@c.us", "g1@g.us"),
            filterChatsForFilter(chats, lists, chatListFilterKey("1")).map { it.id }
        )
        assertEquals(
            listOf("g1@g.us", "p1@g.us"),
            filterChatsForFilter(chats, lists, chatListFilterKey("3")).map { it.id }
        )
        assertEquals(
            listOf("p1@g.us"),
            filterChatsForFilter(chats, lists, chatListFilterKey("4")).map { it.id }
        )
    }

    @Test
    fun filter_otherContainsChatsWithoutCustomLabels() {
        assertEquals(
            listOf("c@c.us", "g1@g.us", "p1@g.us", "d@c.us"),
            filterChatsForFilter(chats, lists, chatListFilterKey("10")).map { it.id }
        )
    }

    @Test
    fun filter_allUnreadAndArchivedPreserveLegacyBehavior() {
        assertEquals(
            listOf("a@c.us", "b@c.us", "c@c.us", "d@c.us"),
            filterChatsForFilter(chats, lists, FILTER_ALL).map { it.id }
        )
        assertEquals(
            listOf("b@c.us"),
            filterChatsForFilter(chats, lists, FILTER_ARCHIVED).map { it.id }
        )
        val fallback = buildChatListFilters(emptyList(), chats)
        assertEquals(
            listOf("All", "Unread", "Archived"),
            fallback.map { it.label }
        )
        assertEquals(
            listOf("a@c.us", "c@c.us"),
            filterChatsForFilter(chats, emptyList(), FILTER_FALLBACK_UNREAD).map { it.id }
        )
    }

    @Test
    fun filter_unknownListFallsBackToAllDirectChats() {
        assertEquals(
            filterChatsForFilter(chats, lists, FILTER_ALL),
            filterChatsForFilter(chats, lists, chatListFilterKey("missing"))
        )
    }

    @Test
    fun chatListEmptyMessagesAndLabelParsing() {
        assertEquals("You're all caught up", chatListFilterEmptyMessage(FILTER_FALLBACK_UNREAD, "Unread"))
        assertEquals("No archived chats", chatListFilterEmptyMessage(FILTER_ARCHIVED, "Archived"))
        assertEquals("No chats in Friends", chatListFilterEmptyMessage(chatListFilterKey("6"), "Friends"))
        assertEquals(setOf("6", "7"), parseChatLabelIds(" 6, 7 ,, 6 "))
        assertTrue(parseChatLabelIds("").isEmpty())
        assertTrue(isOtherChatList(ChatListEntity(id = "10", name = "other", type = 5)))
        assertFalse(isOtherChatList(ChatListEntity(id = "6", name = "Friends", type = 5)))
    }
}
