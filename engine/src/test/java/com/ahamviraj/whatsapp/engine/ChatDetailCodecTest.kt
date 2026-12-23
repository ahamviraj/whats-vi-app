package com.ahamviraj.whatsapp.engine

import com.ahamviraj.whatsapp.core.ipc.ChatDetail
import com.ahamviraj.whatsapp.core.ipc.ChatDetailCodec
import com.ahamviraj.whatsapp.core.ipc.ChatDetailParticipant
import com.ahamviraj.whatsapp.core.ipc.ChatDetailSubgroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDetailCodecTest {

    @Test
    fun roundTrip_preservesGroupDetailsParticipantsAndSubgroups() {
        val original = ChatDetail(
            chatId = "123@g.us",
            requestId = "req-1",
            ok = true,
            kind = "community",
            name = "Design community",
            avatarUrl = "https://avatar",
            avatarFullUrl = "https://avatar-full",
            description = "Community description",
            owner = "Owner Name",
            createdAt = 1700000000L,
            memberCount = 42,
            adminCount = 3,
            participants = listOf(
                ChatDetailParticipant(
                    id = "1@lid",
                    name = "Ada",
                    phone = "+1234",
                    isAdmin = true,
                    isSuperAdmin = true,
                    isMe = true
                ),
                ChatDetailParticipant(
                    id = "2@lid",
                    name = "Grace",
                    isAdmin = true
                )
            ),
            isAdmin = true,
            isSuperAdmin = true,
            isMember = true,
            isAnnounce = true,
            isRestrict = true,
            ephemeralSeconds = 86400,
            membershipApproval = true,
            parentCommunityId = "parent@g.us",
            parentCommunityName = "Parent",
            isParentGroup = true,
            subgroups = listOf(
                ChatDetailSubgroup(
                    id = "sub@g.us",
                    name = "Announcements",
                    memberCount = 25,
                    avatarUrl = "https://sub"
                )
            ),
            subgroupCount = 1,
            followers = 7,
            isVerified = true
        )

        val json = ChatDetailCodec.toJson(original)
        val decoded = ChatDetailCodec.fromJson(json)

        assertEquals(original, decoded)
    }

    @Test
    fun fromJson_handlesMissingOptionalFieldsAndInvalidInput() {
        val minimal = ChatDetailCodec.fromJson("""{"chatId":"c1@c.us","name":"Ada"}""")
        assertEquals("c1@c.us", minimal?.chatId)
        assertEquals("Ada", minimal?.name)
        assertTrue(minimal?.ok == true)
        assertEquals("contact", minimal?.kind)
        assertTrue(minimal?.isMember == true)
        assertFalse(minimal?.isAdmin == true)
        assertTrue(minimal?.participants.orEmpty().isEmpty())
        assertTrue(minimal?.subgroups.orEmpty().isEmpty())

        assertNull(ChatDetailCodec.fromJson(""))
        assertNull(ChatDetailCodec.fromJson("{not json"))
    }
}
