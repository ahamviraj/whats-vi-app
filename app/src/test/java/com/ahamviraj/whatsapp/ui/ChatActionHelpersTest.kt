package com.ahamviraj.whatsapp.ui

import com.ahamviraj.whatsapp.core.db.ChatEntity
import com.ahamviraj.whatsapp.core.ipc.EngineIpc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatActionHelpersTest {

    private fun chat(
        id: String = "c1@c.us",
        isGroup: Boolean = false,
        isCommunity: Boolean = false,
        isChannel: Boolean = false
    ) = ChatEntity(
        id = id,
        name = "Name",
        isGroup = isGroup,
        unreadCount = 0,
        timestamp = 0L,
        archived = false,
        pinned = false,
        lastMessageText = "",
        lastMessageTimestamp = 0L,
        lastMessageFromMe = false,
        updatedAt = 0L,
        isChannel = isChannel,
        isCommunity = isCommunity
    )

    @Test
    fun chatActionFor_selectsDeleteVariantByChatKind() {
        assertEquals(EngineIpc.CHAT_ACTION_DELETE_CHAT, chatActionFor(chat()))
        assertEquals(EngineIpc.CHAT_ACTION_DELETE_CHAT, chatActionFor(chat(isChannel = true)))
        assertEquals(
            EngineIpc.CHAT_ACTION_DELETE_GROUP,
            chatActionFor(chat(id = "g1@g.us", isGroup = true))
        )
        assertEquals(
            EngineIpc.CHAT_ACTION_DELETE_COMMUNITY,
            chatActionFor(chat(id = "p1@g.us", isGroup = true, isCommunity = true))
        )
    }

    @Test
    fun deleteConfirmation_copyMatchesChatKind() {
        assertEquals("Delete chat?", deleteConfirmationTitle(chat()))
        assertEquals("Delete channel chat?", deleteConfirmationTitle(chat(isChannel = true)))
        assertEquals(
            "Delete group?",
            deleteConfirmationTitle(chat(isGroup = true))
        )
        assertEquals(
            "Delete community?",
            deleteConfirmationTitle(chat(isGroup = true, isCommunity = true))
        )
        assertTrue(
            deleteConfirmationMessage(chat(isGroup = true, isCommunity = true))
                .contains("exit this community")
        )
        assertTrue(deleteConfirmationMessage(chat(isGroup = true)).contains("exit this group"))
        assertTrue(deleteConfirmationMessage(chat()).contains("Messages in this chat"))
    }

    @Test
    fun actionMessagesAndDeleteClassification() {
        assertEquals(
            "Chat deleted",
            actionSuccessMessage(EngineIpc.CHAT_ACTION_DELETE_CHAT)
        )
        assertEquals(
            "Exited group",
            actionSuccessMessage(EngineIpc.CHAT_ACTION_EXIT_GROUP)
        )
        assertEquals(
            "Community deleted",
            actionSuccessMessage(EngineIpc.CHAT_ACTION_DELETE_COMMUNITY)
        )
        assertTrue(isDeleteAction(EngineIpc.CHAT_ACTION_DELETE_CHAT))
        assertTrue(isDeleteAction(EngineIpc.CHAT_ACTION_DELETE_GROUP))
        assertTrue(isDeleteAction(EngineIpc.CHAT_ACTION_DELETE_COMMUNITY))
        assertFalse(isDeleteAction(EngineIpc.CHAT_ACTION_DELETE_CONTACT))
        assertFalse(isDeleteAction(EngineIpc.CHAT_ACTION_EXIT_GROUP))
        assertFalse(isDeleteAction(EngineIpc.CHAT_ACTION_EXIT_COMMUNITY))
    }

    @Test
    fun groupManagementActionsAreClassifiedAndHaveSuccessCopy() {
        val actions = listOf(
            EngineIpc.CHAT_ACTION_ADD_MEMBERS,
            EngineIpc.CHAT_ACTION_REMOVE_MEMBER,
            EngineIpc.CHAT_ACTION_PROMOTE_MEMBER,
            EngineIpc.CHAT_ACTION_DEMOTE_MEMBER,
            EngineIpc.CHAT_ACTION_SET_SUBJECT,
            EngineIpc.CHAT_ACTION_SET_DESCRIPTION,
            EngineIpc.CHAT_ACTION_SET_GROUP_PHOTO,
            EngineIpc.CHAT_ACTION_DELETE_GROUP_PHOTO
        )
        actions.forEach { action ->
            assertTrue(action, isGroupManagementAction(action))
            assertFalse(action, isDeleteAction(action))
        }
        assertTrue(isGroupManagementAction(EngineIpc.CHAT_ACTION_CREATE_GROUP))
        assertFalse(isGroupManagementAction(EngineIpc.CHAT_ACTION_DELETE_CHAT))
        assertEquals(
            "Group created",
            actionSuccessMessage(EngineIpc.CHAT_ACTION_CREATE_GROUP)
        )
        assertEquals(
            "Member promoted to admin",
            actionSuccessMessage(EngineIpc.CHAT_ACTION_PROMOTE_MEMBER)
        )
        assertEquals(
            "Group description updated",
            actionSuccessMessage(EngineIpc.CHAT_ACTION_SET_DESCRIPTION)
        )
    }

    @Test
    fun dialerMembersNormalizeSeparators() {
        assertEquals(
            "911234567890,447700900000",
            normalizeDialerMembers(" 911234567890 ,\n 447700900000 ; ")
        )
        assertEquals("", normalizeDialerMembers("  , \n "))
    }
}
