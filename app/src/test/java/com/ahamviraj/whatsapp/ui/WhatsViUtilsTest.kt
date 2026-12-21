package com.ahamviraj.whatsapp.ui

import com.ahamviraj.whatsapp.core.db.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsViUtilsTest {

    private fun message(
        type: String,
        body: String = "",
        fromMe: Boolean = false,
        caption: String = "",
        fileName: String = ""
    ) = MessageEntity(
        id = "m1",
        chatId = "c1",
        fromMe = fromMe,
        timestamp = 1L,
        type = type,
        body = body,
        senderId = "s1",
        isForwarded = false,
        ack = 0,
        updatedAt = 1L,
        caption = caption,
        fileName = fileName
    )

    @Test
    fun typeLabel_avoidsRawPlaceholders() {
        assertEquals("Group updated", typeLabel("gp2"))
        assertEquals("Messages and calls are end-to-end encrypted", typeLabel("e2e_notification"))
        assertEquals("Chat update", typeLabel("notification_template"))
        assertEquals("This message was deleted", typeLabel("revoked"))
        assertEquals("Waiting for this message...", typeLabel("ciphertext"))
        assertEquals("Business message", typeLabel("biz_content_placeholder"))
        assertEquals("Unsupported message", typeLabel("unknown"))
        assertEquals("Some new type", typeLabel("some_new_type"))
        assertEquals("Photo", typeLabel("image"))
    }

    @Test
    fun chatPreviewText_mapsInternalPlaceholdersWithoutTouchingUserText() {
        assertEquals("Group updated", chatPreviewText("[gp2]"))
        assertEquals(
            "Messages and calls are end-to-end encrypted",
            chatPreviewText("[e2e_notification]")
        )
        assertEquals("Chat update", chatPreviewText("[notification_template]"))
        assertEquals("Custom type", chatPreviewText("[custom_type]"))
        assertEquals("[hello]", chatPreviewText("[hello]"))
        assertEquals("Normal message", chatPreviewText("Normal message"))
    }

    @Test
    fun chatPreviewWithSender_avoidsDuplicateYouPrefix() {
        assertEquals("You: Hello", chatPreviewWithSender("Hello", fromMe = true))
        assertEquals("Hello", chatPreviewWithSender("Hello", fromMe = false))
        assertEquals(
            "You deleted this message",
            chatPreviewWithSender("You deleted this message", fromMe = true)
        )
        assertEquals(
            "You turned on disappearing messages",
            chatPreviewWithSender("You turned on disappearing messages", fromMe = true)
        )
        assertEquals("", chatPreviewWithSender("", fromMe = true))
    }

    @Test
    fun messageBody_usesCaptionAndReadableSystemFallbacks() {
        assertEquals(
            "You deleted this message",
            messageBody(message("revoked", fromMe = true))
        )
        assertEquals(
            "This message was deleted",
            messageBody(message("revoked", fromMe = false))
        )
        assertEquals(
            "Sale is live",
            messageBody(message("interactive", caption = "Sale is live"))
        )
        assertEquals(
            "Sale is live",
            messageBody(message("interactive", body = "/9j/4AAQ", caption = "Sale is live"))
        )
        assertEquals(
            "Photo",
            messageBody(message("image", body = "/9j/4AAQ"))
        )
        assertEquals(
            "report.pdf",
            messageBody(message("document", fileName = "report.pdf"))
        )
        assertEquals(
            "Group updated",
            messageBody(message("gp2"))
        )
    }
}
