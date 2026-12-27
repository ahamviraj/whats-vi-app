package com.ahamviraj.whatsapp.ui

import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.ChatListEntity

/**
 * A chip shown above the chat list. [key] identifies the list/filter and is
 * saved across configuration changes.
 */
data class ChatListFilter(
    val key: String,
    val label: String,
    val count: Int = 0
)

const val FILTER_ALL = "all"
const val FILTER_ARCHIVED = "archived"
const val FILTER_FALLBACK_UNREAD = "fallback_unread"
private const val FILTER_LIST_PREFIX = "list:"

fun chatListFilterKey(listId: String): String = FILTER_LIST_PREFIX + listId

fun isOtherChatList(list: ChatListEntity): Boolean =
    list.type == 5 && list.name.trim().equals("Other", ignoreCase = true)

fun parseChatLabelIds(labels: String): Set<String> =
    labels.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

/**
 * Builds the filter chips from the lists fetched from WhatsApp, keeping the
 * existing All/Unread/Archived fallback when no lists are available yet.
 */
fun buildChatListFilters(
    lists: List<ChatListEntity>,
    chats: List<ChatEntity>
): List<ChatListFilter> {
    val active = lists.filter { it.isActive }.sortedWith(
        compareBy<ChatListEntity> { it.orderIndex }
            .thenBy { it.name.lowercase() }
    )
    val out = mutableListOf<ChatListFilter>()
    out += ChatListFilter(
        FILTER_ALL,
        "All",
        chats.count { !it.isChannel && !it.isGroup }
    )
    if (active.isEmpty()) {
        out += ChatListFilter(
            FILTER_FALLBACK_UNREAD,
            "Unread",
            chats.count { !it.isChannel && !it.isGroup && it.unreadCount > 0 }
        )
    } else {
        active.forEach { list ->
            out += ChatListFilter(
                key = chatListFilterKey(list.id),
                label = list.name.ifBlank { list.id },
                count = chatsForList(chats, active, list).size
            )
        }
    }
    out += ChatListFilter(
        FILTER_ARCHIVED,
        "Archived",
        chats.count { it.archived && !it.isChannel && !it.isGroup }
    )
    return out
}

fun filterChatsForFilter(
    chats: List<ChatEntity>,
    lists: List<ChatListEntity>,
    filterKey: String
): List<ChatEntity> {
    val active = lists.filter { it.isActive }
    return when {
        filterKey == FILTER_ALL -> chats.filter { !it.isChannel && !it.isGroup }
        filterKey == FILTER_ARCHIVED ->
            chats.filter { it.archived && !it.isChannel && !it.isGroup }
        filterKey == FILTER_FALLBACK_UNREAD ->
            chats.filter { !it.isChannel && !it.isGroup && it.unreadCount > 0 }
        filterKey.startsWith(FILTER_LIST_PREFIX) -> {
            val id = filterKey.removePrefix(FILTER_LIST_PREFIX)
            val list = active.firstOrNull { it.id == id }
            if (list == null) {
                chats.filter { !it.isChannel && !it.isGroup }
            } else {
                chatsForList(chats, active, list)
            }
        }
        else -> chats.filter { !it.isChannel && !it.isGroup }
    }
}

private fun chatsForList(
    chats: List<ChatEntity>,
    activeLists: List<ChatListEntity>,
    list: ChatListEntity
): List<ChatEntity> {
    val pool = chats.filter { !it.isChannel }
    return when (list.type) {
        1 -> pool.filter { it.unreadCount > 0 }
        2 -> pool.filter { it.isGroup || it.isCommunity }
        3 -> pool.filter {
            it.isFavorite || parseChatLabelIds(it.labels).contains(list.id)
        }
        6 -> pool.filter { it.isCommunity }
        else -> {
            if (isOtherChatList(list)) {
                val customIds = activeLists
                    .filter { it.type == 5 && !isOtherChatList(it) }
                    .map { it.id }
                    .toSet()
                pool.filter { chat ->
                    val labels = parseChatLabelIds(chat.labels)
                    labels.contains(list.id) || labels.none { it in customIds }
                }
            } else {
                pool.filter { parseChatLabelIds(it.labels).contains(list.id) }
            }
        }
    }
}

fun chatListFilterEmptyMessage(filterKey: String, label: String): String = when (filterKey) {
    FILTER_FALLBACK_UNREAD -> "You're all caught up"
    FILTER_ARCHIVED -> "No archived chats"
    else -> "No chats in $label"
}
