package com.ahamviraj.whatsapp.core.ipc

import org.json.JSONArray
import org.json.JSONObject

/** JSON wire codec for the detailed chat/contact/group/community metadata. */
object ChatDetailCodec {

    fun toJson(detail: ChatDetail): String {
        val participants = JSONArray()
        detail.participants.forEach { participant ->
            participants.put(
                JSONObject()
                    .put("id", participant.id)
                    .put("name", participant.name)
                    .put("phone", participant.phone)
                    .put("isAdmin", participant.isAdmin)
                    .put("isSuperAdmin", participant.isSuperAdmin)
                    .put("isMe", participant.isMe)
            )
        }
        val subgroups = JSONArray()
        detail.subgroups.forEach { subgroup ->
            subgroups.put(
                JSONObject()
                    .put("id", subgroup.id)
                    .put("name", subgroup.name)
                    .put("memberCount", subgroup.memberCount)
                    .put("avatarUrl", subgroup.avatarUrl)
            )
        }
        return JSONObject()
            .put("chatId", detail.chatId)
            .put("requestId", detail.requestId)
            .put("ok", detail.ok)
            .put("error", detail.error)
            .put("kind", detail.kind)
            .put("name", detail.name)
            .put("avatarUrl", detail.avatarUrl)
            .put("avatarFullUrl", detail.avatarFullUrl)
            .put("phone", detail.phone)
            .put("username", detail.username)
            .put("about", detail.about)
            .put("isBusiness", detail.isBusiness)
            .put("isEnterprise", detail.isEnterprise)
            .put("isBlocked", detail.isBlocked)
            .put("isMyContact", detail.isMyContact)
            .put("description", detail.description)
            .put("owner", detail.owner)
            .put("createdAt", detail.createdAt)
            .put("memberCount", detail.memberCount)
            .put("adminCount", detail.adminCount)
            .put("participants", participants)
            .put("isAdmin", detail.isAdmin)
            .put("isSuperAdmin", detail.isSuperAdmin)
            .put("isMember", detail.isMember)
            .put("isReadOnly", detail.isReadOnly)
            .put("isAnnounce", detail.isAnnounce)
            .put("isRestrict", detail.isRestrict)
            .put("ephemeralSeconds", detail.ephemeralSeconds)
            .put("membershipApproval", detail.membershipApproval)
            .put("parentCommunityId", detail.parentCommunityId)
            .put("parentCommunityName", detail.parentCommunityName)
            .put("isParentGroup", detail.isParentGroup)
            .put("subgroups", subgroups)
            .put("subgroupCount", detail.subgroupCount)
            .put("isTerminated", detail.isTerminated)
            .put("isSuspended", detail.isSuspended)
            .put("followers", detail.followers)
            .put("isVerified", detail.isVerified)
            .toString()
    }

    fun fromJson(raw: String): ChatDetail? {
        if (raw.isBlank()) return null
        return try {
            fromJson(JSONObject(raw))
        } catch (_: Throwable) {
            null
        }
    }

    fun fromJson(obj: JSONObject): ChatDetail {
        val participants = buildList {
            val array = obj.optJSONArray("participants")
            if (array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(
                        ChatDetailParticipant(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            phone = item.optString("phone"),
                            isAdmin = item.optBoolean("isAdmin"),
                            isSuperAdmin = item.optBoolean("isSuperAdmin"),
                            isMe = item.optBoolean("isMe")
                        )
                    )
                }
            }
        }
        val subgroups = buildList {
            val array = obj.optJSONArray("subgroups")
            if (array != null) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(
                        ChatDetailSubgroup(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            memberCount = item.optInt("memberCount"),
                            avatarUrl = item.optString("avatarUrl")
                        )
                    )
                }
            }
        }
        return ChatDetail(
            chatId = obj.optString("chatId"),
            requestId = obj.optString("requestId"),
            ok = obj.optBoolean("ok", true),
            error = obj.optString("error"),
            kind = obj.optString("kind").ifBlank { "contact" },
            name = obj.optString("name"),
            avatarUrl = obj.optString("avatarUrl"),
            avatarFullUrl = obj.optString("avatarFullUrl"),
            phone = obj.optString("phone"),
            username = obj.optString("username"),
            about = obj.optString("about"),
            isBusiness = obj.optBoolean("isBusiness"),
            isEnterprise = obj.optBoolean("isEnterprise"),
            isBlocked = obj.optBoolean("isBlocked"),
            isMyContact = obj.optBoolean("isMyContact"),
            description = obj.optString("description"),
            owner = obj.optString("owner"),
            createdAt = obj.optLong("createdAt"),
            memberCount = obj.optInt("memberCount"),
            adminCount = obj.optInt("adminCount"),
            participants = participants,
            isAdmin = obj.optBoolean("isAdmin"),
            isSuperAdmin = obj.optBoolean("isSuperAdmin"),
            isMember = obj.optBoolean("isMember", true),
            isReadOnly = obj.optBoolean("isReadOnly"),
            isAnnounce = obj.optBoolean("isAnnounce"),
            isRestrict = obj.optBoolean("isRestrict"),
            ephemeralSeconds = obj.optInt("ephemeralSeconds"),
            membershipApproval = obj.optBoolean("membershipApproval"),
            parentCommunityId = obj.optString("parentCommunityId"),
            parentCommunityName = obj.optString("parentCommunityName"),
            isParentGroup = obj.optBoolean("isParentGroup"),
            subgroups = subgroups,
            subgroupCount = obj.optInt("subgroupCount"),
            isTerminated = obj.optBoolean("isTerminated"),
            isSuspended = obj.optBoolean("isSuspended"),
            followers = obj.optInt("followers"),
            isVerified = obj.optBoolean("isVerified")
        )
    }
}
