package com.ahamviraj.whatsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Mint
import org.json.JSONArray
import org.json.JSONObject

internal data class MessageReaction(
    val emoji: String,
    val count: Int,
    val fromMe: Boolean
)

internal fun parseMessageReactions(raw: String): List<MessageReaction> {
    val text = raw.trim()
    if (text.isEmpty()) return emptyList()
    val merged = LinkedHashMap<String, MessageReaction>()
    fun add(emoji: String, count: Int, fromMe: Boolean) {
        val clean = emoji.trim()
        if (clean.isEmpty()) return
        val existing = merged[clean]
        merged[clean] = if (existing == null) {
            MessageReaction(clean, count.coerceAtLeast(1), fromMe)
        } else {
            existing.copy(
                count = existing.count + count.coerceAtLeast(1),
                fromMe = existing.fromMe || fromMe
            )
        }
    }
    try {
        val array = JSONArray(text)
        for (i in 0 until array.length()) {
            when (val value = array.opt(i)) {
                is JSONObject -> {
                    val emoji = value.optString("emoji")
                        .ifBlank { value.optString("aggregateEmoji") }
                        .ifBlank { value.optString("text") }
                    val senders = value.optJSONArray("senders")
                    val senderCount = senders?.length() ?: 0
                    val count = when {
                        senderCount > 0 -> senderCount
                        value.has("count") -> value.optInt("count", 1)
                        else -> 1
                    }
                    add(emoji, count, value.optBoolean("fromMe"))
                }
                is String -> add(value, 1, false)
            }
        }
    } catch (_: Throwable) {
        add(text, 1, false)
    }
    return merged.values.toList()
}

@Composable
internal fun MessageReactionBadges(
    message: MessageEntity,
    modifier: Modifier = Modifier
) {
    val reactions = remember(message.reactions) { parseMessageReactions(message.reactions) }
    if (reactions.isEmpty()) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        reactions.take(4).forEach { reaction ->
            Surface(
                shape = CircleShape,
                color = if (reaction.fromMe) Mint else Card,
                border = BorderStroke(1.dp, Line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = reaction.emoji,
                        fontSize = 11.sp,
                        color = Ink
                    )
                    if (reaction.count > 1) {
                        Text(
                            text = reaction.count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Ink
                        )
                    }
                }
            }
        }
    }
}
