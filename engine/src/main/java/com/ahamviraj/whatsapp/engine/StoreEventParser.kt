package com.ahamviraj.whatsapp.engine

import com.ahamviraj.whatsapp.core.db.CallEntity
import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.db.ChatListEntity
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.core.db.StatusEntity
import com.ahamviraj.whatsapp.core.ipc.CallStateInfo
import com.ahamviraj.whatsapp.core.ipc.UserProfile
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON parsing helpers for events emitted by [StoreScript].
 *
 * Keeping parsing free of Android service state makes the protocol between the
 * WebView bridge and [EngineService] unit-testable on the JVM.
 */
internal object StoreEventParser {

    data class SendResultEvent(
        val chatId: String,
        val ok: Boolean,
        val error: String,
        val messageId: String,
        val requestId: String
    )

    data class ActionResultEvent(
        val chatId: String,
        val messageId: String,
        val action: String,
        val ok: Boolean,
        val error: String
    )

    data class MediaStartEvent(
        val messageId: String,
        val requestId: String,
        val size: Long,
        val mimeType: String
    )

    data class MediaChunkEvent(
        val messageId: String,
        val requestId: String,
        val data: String
    )

    data class MediaEndEvent(
        val messageId: String,
        val requestId: String
    )

    data class MediaErrorEvent(
        val messageId: String,
        val requestId: String,
        val error: String
    )

    data class CallCapabilityEvent(
        val available: Boolean,
        val reason: String
    )

    data class ProfileUpdateEvent(
        val field: String,
        val ok: Boolean,
        val error: String,
        val requestId: String
    )

    data class LogoutEvent(
        val ok: Boolean,
        val error: String
    )

    data class ChatActionResultEvent(
        val chatId: String,
        val action: String,
        val ok: Boolean,
        val error: String,
        val requestId: String,
        val removedChatIds: List<String>,
        val resultChatId: String = "",
        val resultName: String = ""
    )

    data class StartChatEvent(
        val requestId: String,
        val ok: Boolean,
        val error: String,
        val chatId: String,
        val name: String,
        val phone: String,
        val mode: String
    )

    data class ChatDetailEvent(
        val chatId: String,
        val requestId: String,
        val ok: Boolean,
        val error: String,
        val data: String
    )

    fun parseSendResult(obj: JSONObject): SendResultEvent = SendResultEvent(
        chatId = obj.optString("chatId"),
        ok = obj.optBoolean("ok"),
        error = obj.optString("error"),
        messageId = obj.optString("messageId"),
        requestId = obj.optString("requestId")
    )

    fun parseActionResult(obj: JSONObject): ActionResultEvent = ActionResultEvent(
        chatId = obj.optString("chatId"),
        messageId = obj.optString("messageId"),
        action = obj.optString("action"),
        ok = obj.optBoolean("ok"),
        error = obj.optString("error")
    )

    fun parseMediaStart(obj: JSONObject): MediaStartEvent = MediaStartEvent(
        messageId = obj.optString("messageId"),
        requestId = obj.optString("requestId"),
        size = obj.optLong("size"),
        mimeType = obj.optString("mimeType")
    )

    fun parseMediaChunk(obj: JSONObject): MediaChunkEvent = MediaChunkEvent(
        messageId = obj.optString("messageId"),
        requestId = obj.optString("requestId"),
        data = obj.optString("data")
    )

    fun parseMediaEnd(obj: JSONObject): MediaEndEvent = MediaEndEvent(
        messageId = obj.optString("messageId"),
        requestId = obj.optString("requestId")
    )

    fun parseMediaError(obj: JSONObject): MediaErrorEvent = MediaErrorEvent(
        messageId = obj.optString("messageId"),
        requestId = obj.optString("requestId"),
        error = obj.optString("error").ifBlank { "Media download failed" }
    )

    fun parseCallCapability(obj: JSONObject): CallCapabilityEvent {
        val data = obj.optJSONObject("data")
        return CallCapabilityEvent(
            available = data?.optBoolean("available") ?: false,
            reason = data?.optString("reason").orEmpty()
        )
    }

    fun parseCallState(obj: JSONObject): CallStateInfo = CallStateInfo(
        phase = obj.optString("phase", "idle"),
        available = obj.optBoolean("available"),
        reason = obj.optString("reason"),
        callId = obj.optString("callId"),
        chatId = obj.optString("chatId"),
        peerName = obj.optString("peerName"),
        outgoing = obj.optBoolean("outgoing"),
        isVideo = obj.optBoolean("isVideo"),
        muted = obj.optBoolean("muted"),
        connectedAt = obj.optLong("connectedAt"),
        error = obj.optString("error")
    )

    fun parseProfile(obj: JSONObject): UserProfile {
        val data = obj.optJSONObject("data") ?: obj
        val duration = data.optInt("aboutDuration", 86400)
        return UserProfile(
            loaded = data.optBoolean("loaded"),
            name = data.optString("name"),
            about = data.optString("about"),
            aboutEmoji = data.optString("aboutEmoji"),
            phone = data.optString("phone"),
            avatarUrl = data.optString("avatarUrl"),
            aboutDurationSeconds = if (duration > 0) duration else 86400
        )
    }

    fun parseProfileUpdate(obj: JSONObject): ProfileUpdateEvent = ProfileUpdateEvent(
        field = obj.optString("field"),
        ok = obj.optBoolean("ok"),
        error = obj.optString("error"),
        requestId = obj.optString("requestId")
    )

    fun parseLogout(obj: JSONObject): LogoutEvent = LogoutEvent(
        ok = obj.optBoolean("ok"),
        error = obj.optString("error")
    )

    fun parseChatActionResult(obj: JSONObject): ChatActionResultEvent {
        val removed = buildList {
            val array = obj.optJSONArray("removedChatIds")
            if (array != null) {
                for (i in 0 until array.length()) {
                    val id = array.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }
        return ChatActionResultEvent(
            chatId = obj.optString("chatId"),
            action = obj.optString("action"),
            ok = obj.optBoolean("ok"),
            error = obj.optString("error"),
            requestId = obj.optString("requestId"),
            removedChatIds = removed.distinct(),
            resultChatId = obj.optString("resultChatId"),
            resultName = obj.optString("resultName")
        )
    }

    fun parseStartChat(obj: JSONObject): StartChatEvent = StartChatEvent(
        requestId = obj.optString("requestId"),
        ok = obj.optBoolean("ok"),
        error = obj.optString("error"),
        chatId = obj.optString("chatId"),
        name = obj.optString("name"),
        phone = obj.optString("phone"),
        mode = obj.optString("mode", "chat")
    )

    fun parseChatDetailEvent(obj: JSONObject): ChatDetailEvent {
        val data = obj.optJSONObject("data")
        return ChatDetailEvent(
            chatId = obj.optString("chatId"),
            requestId = obj.optString("requestId"),
            ok = obj.optBoolean("ok", data != null),
            error = obj.optString("error"),
            data = data?.toString().orEmpty()
        )
    }

    fun parseChats(array: JSONArray?, now: Long = System.currentTimeMillis()): List<ChatEntity> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                add(
                    ChatEntity(
                        id = id,
                        name = o.optString("name"),
                        isGroup = o.optBoolean("isGroup"),
                        unreadCount = o.optInt("unreadCount"),
                        timestamp = o.optLong("timestamp"),
                        archived = o.optBoolean("archived"),
                        pinned = o.optBoolean("pinned"),
                        lastMessageText = o.optString("lastMessageText"),
                        lastMessageTimestamp = o.optLong("lastMessageTimestamp"),
                        lastMessageFromMe = o.optBoolean("lastMessageFromMe"),
                        updatedAt = now,
                        avatarUrl = o.optString("avatarUrl"),
                        avatarFullUrl = o.optString("avatarFullUrl"),
                        phoneNumber = o.optString("phoneNumber"),
                        about = o.optString("about"),
                        isChannel = o.optBoolean("isChannel"),
                        isCommunity = o.optBoolean("isCommunity"),
                        labels = parseLabelIds(o),
                        isFavorite = o.optBoolean("isFavorite")
                    )
                )
            }
        }
    }

    private fun parseLabelIds(o: JSONObject): String {
        val array = o.optJSONArray("labels")
        if (array != null) {
            return buildList {
                for (i in 0 until array.length()) {
                    val item = array.opt(i)
                    val value = when (item) {
                        is JSONObject -> item.optString("id")
                        else -> item?.toString().orEmpty()
                    }.trim()
                    if (value.isNotEmpty()) add(value)
                }
            }.distinct().joinToString(",")
        }
        return o.optString("labels")
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
    }

    fun parseChatLists(
        root: JSONObject,
        now: Long = System.currentTimeMillis()
    ): List<ChatListEntity> {
        val array = root.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                if (id.isBlank()) continue
                add(
                    ChatListEntity(
                        id = id,
                        name = o.optString("name").ifBlank { id },
                        colorIndex = o.optInt("colorIndex"),
                        count = o.optInt("count"),
                        chatCount = o.optInt("chatCount"),
                        orderIndex = o.optInt("orderIndex", i),
                        isActive = o.optBoolean("isActive", true),
                        type = o.optInt("type", 5),
                        isImmutable = o.optBoolean("isImmutable"),
                        updatedAt = now
                    )
                )
            }
        }
    }

    fun parseCalls(array: JSONArray?, now: Long = System.currentTimeMillis()): List<CallEntity> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val chatId = o.optString("chatId")
                if (id.isBlank() || chatId.isBlank()) continue
                add(
                    CallEntity(
                        id = id,
                        chatId = chatId,
                        chatName = o.optString("chatName"),
                        isGroup = o.optBoolean("isGroup"),
                        outgoing = o.optBoolean("outgoing"),
                        isVideo = o.optBoolean("isVideo"),
                        outcome = o.optString("outcome"),
                        durationSeconds = o.optInt("durationSeconds").coerceAtLeast(0),
                        timestamp = o.optLong("timestamp"),
                        updatedAt = now
                    )
                )
            }
        }
    }

    fun parseStatuses(root: JSONObject, now: Long = System.currentTimeMillis()): List<StatusEntity> {
        val items = root.optJSONArray("data")
        return buildList {
            val me = root.optJSONObject("me")
            if (me != null) {
                add(me.toStatusEntity(now))
            }
            if (items != null) {
                for (i in 0 until items.length()) {
                    val o = items.optJSONObject(i) ?: continue
                    if (o.optString("id").isNotBlank()) add(o.toStatusEntity(now))
                }
            }
        }
    }

    private fun JSONObject.toStatusEntity(now: Long): StatusEntity {
        val jsonItems = optJSONArray("items") ?: JSONArray()
        return StatusEntity(
            id = optString("id"),
            name = optString("name"),
            phoneNumber = optString("phoneNumber"),
            about = optString("about"),
            avatarUrl = optString("avatarUrl"),
            latestTimestamp = optLong("latestTimestamp"),
            unviewedCount = optInt("unviewedCount"),
            itemsJson = jsonItems.toString(),
            updatedAt = now
        )
    }

    fun parseMessages(array: JSONArray?, now: Long = System.currentTimeMillis()): List<MessageEntity> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                add(o.toMessageEntity(now) ?: continue)
            }
        }
    }

    fun parseMessage(obj: JSONObject, now: Long = System.currentTimeMillis()): MessageEntity? =
        obj.toMessageEntity(now)

    private fun JSONObject.toMessageEntity(now: Long): MessageEntity? {
        val id = optString("id")
        val chatId = optString("chatId")
        if (id.isBlank() || chatId.isBlank()) return null
        return MessageEntity(
            id = id,
            chatId = chatId,
            fromMe = optBoolean("fromMe"),
            timestamp = optLong("timestamp"),
            type = optString("type", "unknown"),
            body = optString("body"),
            senderId = optString("senderId"),
            isForwarded = optBoolean("isForwarded"),
            ack = optInt("ack"),
            updatedAt = now,
            caption = optString("caption"),
            thumbnail = optString("thumbnail"),
            mimeType = optString("mimeType"),
            mediaWidth = optInt("mediaWidth"),
            mediaHeight = optInt("mediaHeight"),
            mediaDuration = optInt("mediaDuration"),
            fileName = optString("fileName"),
            mediaSize = optLong("mediaSize"),
            reactions = optString("reactions")
        )
    }

    fun parseError(obj: JSONObject, maxLength: Int): String =
        obj.optString("error").take(maxLength)

    fun mediaKey(messageId: String, requestId: String): String =
        requestId.ifBlank { messageId }

    fun safeFileName(messageId: String): String =
        messageId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
}
