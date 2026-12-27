package com.ahamviraj.whatsapp.engine

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreEventParserTest {

    @Test
    fun parseSendResult_preservesRequestIdAndFailureDetails() {
        val result = StoreEventParser.parseSendResult(
            JSONObject(
                """
                {
                  "type": "send-result",
                  "chatId": "chat-1",
                  "ok": false,
                  "error": "send failed",
                  "messageId": "msg-1",
                  "requestId": "req-42"
                }
                """.trimIndent()
            )
        )

        assertEquals("chat-1", result.chatId)
        assertFalse(result.ok)
        assertEquals("send failed", result.error)
        assertEquals("msg-1", result.messageId)
        assertEquals("req-42", result.requestId)
    }

    @Test
    fun parseSendResult_defaultsMissingFields() {
        val result = StoreEventParser.parseSendResult(JSONObject("""{"ok":true}"""))

        assertEquals("", result.chatId)
        assertTrue(result.ok)
        assertEquals("", result.error)
        assertEquals("", result.messageId)
        assertEquals("", result.requestId)
    }

    @Test
    fun parseActionResult_readsDeleteMetadata() {
        val result = StoreEventParser.parseActionResult(
            JSONObject(
                """
                {
                  "chatId": "chat-1",
                  "messageId": "msg-9",
                  "action": "delete",
                  "ok": true,
                  "error": ""
                }
                """.trimIndent()
            )
        )

        assertEquals("chat-1", result.chatId)
        assertEquals("msg-9", result.messageId)
        assertEquals("delete", result.action)
        assertTrue(result.ok)
        assertEquals("", result.error)
    }

    @Test
    fun parseMediaEvents_carryCorrelationId() {
        val start = StoreEventParser.parseMediaStart(
            JSONObject(
                """
                {
                  "messageId": "msg-1",
                  "requestId": "req-7",
                  "size": 4096,
                  "mimeType": "image/jpeg"
                }
                """.trimIndent()
            )
        )
        assertEquals("msg-1", start.messageId)
        assertEquals("req-7", start.requestId)
        assertEquals(4096L, start.size)
        assertEquals("image/jpeg", start.mimeType)

        val chunk = StoreEventParser.parseMediaChunk(
            JSONObject("""{"messageId":"msg-1","requestId":"req-7","data":"YWJj"}""")
        )
        assertEquals("msg-1", chunk.messageId)
        assertEquals("req-7", chunk.requestId)
        assertEquals("YWJj", chunk.data)

        val end = StoreEventParser.parseMediaEnd(
            JSONObject("""{"messageId":"msg-1","requestId":"req-7"}""")
        )
        assertEquals("msg-1", end.messageId)
        assertEquals("req-7", end.requestId)
    }

    @Test
    fun parseMediaError_usesFallbackErrorWhenBlank() {
        val explicit = StoreEventParser.parseMediaError(
            JSONObject("""{"messageId":"m","requestId":"r","error":"decrypt failed"}""")
        )
        assertEquals("decrypt failed", explicit.error)

        val fallback = StoreEventParser.parseMediaError(
            JSONObject("""{"messageId":"m","requestId":"r","error":"   "}""")
        )
        assertEquals("Media download failed", fallback.error)
    }

    @Test
    fun mediaKey_prefersRequestIdThenFallsBackToMessageId() {
        assertEquals("req-1", StoreEventParser.mediaKey("msg-1", "req-1"))
        assertEquals("msg-1", StoreEventParser.mediaKey("msg-1", ""))
        assertEquals("msg-1", StoreEventParser.mediaKey("msg-1", "   "))
    }

    @Test
    fun parseCallCapability_andCallState_useSafeDefaults() {
        val capability = StoreEventParser.parseCallCapability(
            JSONObject("""{"data":{"available":true,"reason":"ok"}}""")
        )
        assertTrue(capability.available)
        assertEquals("ok", capability.reason)

        val missingCapability = StoreEventParser.parseCallCapability(JSONObject("{}"))
        assertFalse(missingCapability.available)
        assertEquals("", missingCapability.reason)

        val call = StoreEventParser.parseCallState(
            JSONObject(
                """
                {
                  "phase": "incoming",
                  "available": true,
                  "reason": "",
                  "callId": "call-3",
                  "chatId": "chat-1",
                  "peerName": "Alice",
                  "outgoing": false,
                  "isVideo": false,
                  "muted": true,
                  "connectedAt": 0,
                  "error": ""
                }
                """.trimIndent()
            )
        )
        assertEquals("incoming", call.phase)
        assertTrue(call.available)
        assertEquals("call-3", call.callId)
        assertEquals("chat-1", call.chatId)
        assertEquals("Alice", call.peerName)
        assertTrue(call.muted)
        assertTrue(call.isRinging)

        val defaults = StoreEventParser.parseCallState(JSONObject("{}"))
        assertEquals("idle", defaults.phase)
        assertEquals("", defaults.callId)
    }

    @Test
    fun parseChats_skipsBlankIdsAndMapsContactFields() {
        val chatsJson = JSONArray(
            """
            [
              {"id":"chat-1","name":"Alice","isGroup":false,"unreadCount":2,
               "timestamp":10,"archived":false,"pinned":true,"lastMessageText":"Hi",
               "lastMessageTimestamp":11,"lastMessageFromMe":true,"avatarUrl":"https://a",
               "avatarFullUrl":"https://a/full","phoneNumber":"+123","about":"hey",
               "isChannel":true,"isCommunity":false},
              {"id":"","name":"ignored"},
              {"id":"chat-2"}
            ]
            """.trimIndent()
        )

        val chats = StoreEventParser.parseChats(chatsJson, now = 999L)

        assertEquals(2, chats.size)
        val first = chats.first()
        assertEquals("chat-1", first.id)
        assertEquals("Alice", first.name)
        assertEquals(2, first.unreadCount)
        assertEquals(10L, first.timestamp)
        assertTrue(first.pinned)
        assertEquals("Hi", first.lastMessageText)
        assertTrue(first.lastMessageFromMe)
        assertEquals("https://a", first.avatarUrl)
        assertEquals("https://a/full", first.avatarFullUrl)
        assertEquals("+123", first.phoneNumber)
        assertEquals("hey", first.about)
        assertTrue(first.isChannel)
        assertEquals(false, first.isCommunity)
        assertEquals(999L, first.updatedAt)
        assertEquals("chat-2", chats.last().id)
        assertTrue(StoreEventParser.parseChats(null).isEmpty())
    }

    @Test
    fun parseChats_readsLabelsAndFavoriteFlag() {
        val chats = StoreEventParser.parseChats(
            JSONArray(
                """
                [
                  {"id":"chat-1","labels":["6","7","6"],"isFavorite":true},
                  {"id":"chat-2","labels":"8, 9, ,8"}
                ]
                """.trimIndent()
            ),
            now = 500L
        )

        assertEquals(2, chats.size)
        assertEquals("6,7", chats[0].labels)
        assertTrue(chats[0].isFavorite)
        assertEquals("8,9", chats[1].labels)
        assertFalse(chats[1].isFavorite)
    }

    @Test
    fun parseChatLists_readsListsAndAppliesDefaults() {
        val lists = StoreEventParser.parseChatLists(
            JSONObject(
                """
                {
                  "type": "chat-lists",
                  "data": [
                    {"id":"1","name":"Unread","colorIndex":0,"count":4,
                     "orderIndex":2,"isActive":true,"type":1,"isImmutable":true},
                    {"id":"6","name":"Friends","orderIndex":6,"type":5},
                    {"id":"","name":"ignored"},
                    {"id":"7"}
                  ]
                }
                """.trimIndent()
            ),
            now = 700L
        )

        assertEquals(3, lists.size)
        val unread = lists[0]
        assertEquals("1", unread.id)
        assertEquals("Unread", unread.name)
        assertEquals(4, unread.count)
        assertEquals(2, unread.orderIndex)
        assertTrue(unread.isActive)
        assertEquals(1, unread.type)
        assertTrue(unread.isImmutable)
        assertEquals(700L, unread.updatedAt)
        assertEquals("Friends", lists[1].name)
        assertEquals("7", lists[2].id)
        assertEquals("7", lists[2].name)
        assertTrue(lists[2].isActive)
        assertEquals(5, lists[2].type)
        assertTrue(StoreEventParser.parseChatLists(JSONObject("{}")).isEmpty())
    }

    @Test
    fun parseStartChat_readsResultAndDefaultsMode() {
        val result = StoreEventParser.parseStartChat(
            JSONObject(
                """
                {
                  "type": "start-chat-result",
                  "requestId": "req-start",
                  "ok": true,
                  "error": "",
                  "chatId": "123@c.us",
                  "name": "Alice",
                  "phone": "+123",
                  "mode": "call"
                }
                """.trimIndent()
            )
        )
        assertEquals("req-start", result.requestId)
        assertTrue(result.ok)
        assertEquals("123@c.us", result.chatId)
        assertEquals("Alice", result.name)
        assertEquals("+123", result.phone)
        assertEquals("call", result.mode)

        val defaults = StoreEventParser.parseStartChat(
            JSONObject("""{"ok":false,"error":"not on WhatsApp"}""")
        )
        assertFalse(defaults.ok)
        assertEquals("not on WhatsApp", defaults.error)
        assertEquals("chat", defaults.mode)
    }

    @Test
    fun parseChatActionResult_readsCreatedGroupFields() {
        val created = StoreEventParser.parseChatActionResult(
            JSONObject(
                """
                {
                  "chatId": "",
                  "action": "create_group",
                  "ok": true,
                  "requestId": "req-new",
                  "resultChatId": "g9@g.us",
                  "resultName": "Weekend"
                }
                """.trimIndent()
            )
        )
        assertTrue(created.ok)
        assertEquals("create_group", created.action)
        assertEquals("g9@g.us", created.resultChatId)
        assertEquals("Weekend", created.resultName)
        assertEquals("req-new", created.requestId)
    }

    @Test
    fun parseCalls_skipsBlankIdsAndClampsDuration() {
        val calls = StoreEventParser.parseCalls(
            JSONArray(
                """
                [
                  {"id":"call-1","chatId":"chat-1","chatName":"Alice","isGroup":false,
                   "outgoing":true,"isVideo":true,"outcome":"Completed",
                   "durationSeconds":425,"timestamp":1700000000},
                  {"id":"","chatId":"chat-1"},
                  {"id":"call-2","chatId":"","chatName":"Ignored"},
                  {"id":"call-3","chatId":"group-1","chatName":"Team","isGroup":true,
                   "outgoing":false,"isVideo":false,"outcome":"Missed",
                   "durationSeconds":-4,"timestamp":1700000100}
                ]
                """.trimIndent()
            ),
            now = 900L
        )

        assertEquals(2, calls.size)
        val first = calls.first()
        assertEquals("call-1", first.id)
        assertEquals("Alice", first.chatName)
        assertTrue(first.outgoing)
        assertTrue(first.isVideo)
        assertEquals("Completed", first.outcome)
        assertEquals(425, first.durationSeconds)
        assertEquals(1_700_000_000L, first.timestamp)
        assertEquals(900L, first.updatedAt)
        val second = calls.last()
        assertEquals("call-3", second.id)
        assertTrue(second.isGroup)
        assertFalse(second.outgoing)
        assertEquals("Missed", second.outcome)
        assertEquals(0, second.durationSeconds)
        assertTrue(StoreEventParser.parseCalls(null).isEmpty())
    }

    @Test
    fun parseStatuses_includesMeAndSkipsBlankEntries() {
        val statuses = StoreEventParser.parseStatuses(
            JSONObject(
                """
                {
                  "me": {"id":"me","name":"Me","items":[{"id":"s1"}]},
                  "data": [
                    {"id":"other","name":"Bob","latestTimestamp":42,"unviewedCount":1},
                    {"id":"","name":"ignored"}
                  ]
                }
                """.trimIndent()
            ),
            now = 123L
        )

        assertEquals(2, statuses.size)
        assertEquals("me", statuses[0].id)
        assertEquals(123L, statuses[0].updatedAt)
        assertEquals("[{\"id\":\"s1\"}]", statuses[0].itemsJson)
        assertEquals("other", statuses[1].id)
        assertEquals(42L, statuses[1].latestTimestamp)
        assertEquals(1, statuses[1].unviewedCount)
    }

    @Test
    fun parseMessages_skipsInvalidAndMapsMediaFields() {
        val messagesJson = JSONArray(
            """
            [
              {"id":"m1","chatId":"c1","fromMe":true,"timestamp":100,"type":"image",
               "body":"","senderId":"me","isForwarded":true,"ack":3,"caption":"cap",
               "thumbnail":"thumb","mimeType":"image/png","mediaWidth":10,"mediaHeight":20,
               "mediaDuration":0,"fileName":"a.png","mediaSize":1234,
               "reactions":"[{\"emoji\":\"👍\",\"senders\":[\"u1\"]}]"},
              {"id":"","chatId":"c1"},
              {"id":"m2","chatId":""},
              {"id":"m3","chatId":"c1"}
            ]
            """.trimIndent()
        )

        val messages = StoreEventParser.parseMessages(messagesJson, now = 777L)

        assertEquals(2, messages.size)
        val first = messages[0]
        assertEquals("m1", first.id)
        assertEquals("c1", first.chatId)
        assertTrue(first.fromMe)
        assertEquals("image", first.type)
        assertTrue(first.isForwarded)
        assertEquals(3, first.ack)
        assertEquals("cap", first.caption)
        assertEquals("thumb", first.thumbnail)
        assertEquals("image/png", first.mimeType)
        assertEquals(10, first.mediaWidth)
        assertEquals(20, first.mediaHeight)
        assertEquals("a.png", first.fileName)
        assertEquals(1234L, first.mediaSize)
        assertEquals("[{\"emoji\":\"👍\",\"senders\":[\"u1\"]}]", first.reactions)
        assertEquals(777L, first.updatedAt)

        val second = messages[1]
        assertEquals("m3", second.id)
        assertEquals("unknown", second.type)
        assertEquals("", second.caption)
        assertEquals("", second.reactions)
        assertNull(StoreEventParser.parseMessage(JSONObject("""{"id":"x"}""")))
        assertTrue(StoreEventParser.parseMessages(null).isEmpty())
    }

    @Test
    fun parseProfile_readsNestedDataAndDefaultsDuration() {
        val profile = StoreEventParser.parseProfile(
            JSONObject(
                """
                {
                  "type": "profile",
                  "data": {
                    "loaded": true,
                    "name": "Viraj",
                    "about": "Hello",
                    "aboutEmoji": "hi",
                    "aboutDuration": 3600,
                    "phone": "+123",
                    "avatarUrl": "https://avatar"
                  }
                }
                """.trimIndent()
            )
        )
        assertTrue(profile.loaded)
        assertEquals("Viraj", profile.name)
        assertEquals("Hello", profile.about)
        assertEquals("hi", profile.aboutEmoji)
        assertEquals(3600, profile.aboutDurationSeconds)
        assertEquals("+123", profile.phone)
        assertEquals("https://avatar", profile.avatarUrl)

        val defaults = StoreEventParser.parseProfile(JSONObject("{}"))
        assertFalse(defaults.loaded)
        assertEquals(86400, defaults.aboutDurationSeconds)
        assertEquals("", defaults.name)
    }

    @Test
    fun parseProfileUpdateAndLogout_preserveFailureDetails() {
        val update = StoreEventParser.parseProfileUpdate(
            JSONObject(
                """
                {
                  "field": "name",
                  "ok": false,
                  "error": "name too long",
                  "requestId": "req-5"
                }
                """.trimIndent()
            )
        )
        assertEquals("name", update.field)
        assertFalse(update.ok)
        assertEquals("name too long", update.error)
        assertEquals("req-5", update.requestId)

        val logout = StoreEventParser.parseLogout(
            JSONObject("{\"ok\":false,\"error\":\"logout failed\"}")
        )
        assertFalse(logout.ok)
        assertEquals("logout failed", logout.error)

        val okLogout = StoreEventParser.parseLogout(JSONObject("{\"ok\":true}"))
        assertTrue(okLogout.ok)
        assertEquals("", okLogout.error)
    }

    @Test
    fun parseChatDetailEvent_readsDataAndErrorStates() {
        val ok = StoreEventParser.parseChatDetailEvent(
            JSONObject(
                """
                {
                  "type": "chat-detail",
                  "chatId": "g1@g.us",
                  "requestId": "req-detail",
                  "ok": true,
                  "error": "",
                  "data": {"chatId": "g1@g.us", "kind": "group", "name": "Team"}
                }
                """.trimIndent()
            )
        )
        assertTrue(ok.ok)
        assertEquals("g1@g.us", ok.chatId)
        assertEquals("req-detail", ok.requestId)
        assertEquals("", ok.error)
        assertTrue(ok.data.contains("\"name\":\"Team\""))

        val failed = StoreEventParser.parseChatDetailEvent(
            JSONObject(
                """
                {
                  "type": "chat-detail",
                  "chatId": "c1@c.us",
                  "requestId": "req-2",
                  "ok": false,
                  "error": "chat not found"
                }
                """.trimIndent()
            )
        )
        assertFalse(failed.ok)
        assertEquals("chat not found", failed.error)
        assertEquals("", failed.data)

        val implicit = StoreEventParser.parseChatDetailEvent(
            JSONObject(
                """{"chatId":"c2@c.us","data":{"name":"Ada"}}"""
            )
        )
        assertTrue(implicit.ok)
        assertEquals("", implicit.requestId)
    }

    @Test
    fun parseChatActionResult_preservesRemovedIdsAndFailureDetails() {
        val ok = StoreEventParser.parseChatActionResult(
            JSONObject(
                """
                {
                  "type": "chat-action-result",
                  "chatId": "g1@g.us",
                  "action": "delete_group",
                  "ok": true,
                  "error": "",
                  "requestId": "req-9",
                  "removedChatIds": ["g1@g.us", "", "g2@g.us", "g1@g.us"]
                }
                """.trimIndent()
            )
        )
        assertEquals("g1@g.us", ok.chatId)
        assertEquals("delete_group", ok.action)
        assertTrue(ok.ok)
        assertEquals("req-9", ok.requestId)
        assertEquals(listOf("g1@g.us", "g2@g.us"), ok.removedChatIds)

        val failed = StoreEventParser.parseChatActionResult(
            JSONObject(
                """
                {
                  "chatId": "c1@c.us",
                  "action": "delete_chat",
                  "ok": false,
                  "error": "could not delete chat"
                }
                """.trimIndent()
            )
        )
        assertFalse(failed.ok)
        assertEquals("could not delete chat", failed.error)
        assertTrue(failed.removedChatIds.isEmpty())
    }

    @Test
    fun parseError_truncatesAndSafeFileName_sanitizes() {
        val longError = "x".repeat(250)
        assertEquals(
            200,
            StoreEventParser.parseError(JSONObject().put("error", longError), 200).length
        )

        assertEquals("abc_DEF_1.2", StoreEventParser.safeFileName("abc/DEF 1.2"))
        assertEquals(100, StoreEventParser.safeFileName("a".repeat(150)).length)
    }
}
