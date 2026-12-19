package com.ahamviraj.whatsapp.ui

import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.ahamviraj.whatsapp.core.db.MessageEntity
import com.ahamviraj.whatsapp.ui.theme.Mint
import com.ahamviraj.whatsapp.ui.theme.Ink
import org.json.JSONArray
import java.util.Calendar
import java.util.Date

internal data class StatusItem(
    val id: String,
    val type: String,
    val text: String,
    val preview: String,
    val caption: String,
    val timestamp: Long,
    val viewed: Boolean
)

internal fun parseStatusItems(json: String): List<StatusItem> = try {
    val array = JSONArray(json)
    buildList {
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            add(
                StatusItem(
                    id = item.optString("id"),
                    type = item.optString("type", "chat"),
                    text = item.optString("text"),
                    preview = item.optString("preview"),
                    caption = item.optString("caption"),
                    timestamp = item.optLong("timestamp"),
                    viewed = item.optBoolean("viewed")
                )
            )
        }
    }
} catch (_: Throwable) {
    emptyList()
}

internal fun formatPhoneNumber(raw: String): String {
    if (raw.endsWith("@lid")) return ""
    val digits = raw.trim().substringBefore('@').filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    return when {
        digits.length == 12 && digits.startsWith("91") ->
            "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
        digits.length == 10 ->
            "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
        digits.length == 11 && digits.startsWith("0") ->
            "+91 ${digits.substring(1, 6)} ${digits.substring(6)}"
        else -> "+$digits"
    }
}

internal const val QR_SIZE_PX = 768
internal const val SEND_TIMEOUT_MS = 15_000L
internal const val MEDIA_SEND_TIMEOUT_MS = 45_000L
private const val MAX_IMAGE_DIMENSION = 1600

internal fun formatCount(value: Int): String = when {
    value >= 1_000_000 -> "%.1fm".format(value / 1_000_000f).replace(".0m", "m")
    value >= 1_000 -> "%.1fk".format(value / 1_000f).replace(".0k", "k")
    else -> value.toString()
}

internal fun isMediaMessage(type: String): Boolean = when (type) {
    "image", "video", "ptt", "audio", "document", "sticker", "gif", "ptv", "album" -> true
    else -> false
}

internal fun isImageMessage(type: String): Boolean = when (type) {
    "image", "sticker", "gif" -> true
    else -> false
}

internal fun isDownloadableImage(type: String): Boolean = isImageMessage(type)

internal fun isVideoLike(type: String): Boolean = type == "video" || type == "ptv" || type == "gif"

internal fun messageBody(message: MessageEntity): String {
    val body = message.body
    if (body.isBlank()) return typeLabel(message.type)
    if (isMediaMessage(message.type) && body.startsWith("/9j/")) {
        return typeLabel(message.type)
    }
    return body
}

internal fun mediaLabel(type: String): String = when (type) {
    "image" -> "Photo"
    "video" -> "Video"
    "ptt" -> "Voice message"
    "audio" -> "Audio"
    "document" -> "Document"
    "sticker" -> "Sticker"
    "gif" -> "GIF"
    "ptv" -> "Video message"
    "album" -> "Album"
    else -> typeLabel(type)
}

internal fun decodeBase64Bitmap(raw: String): ImageBitmap? = try {
    val bytes = Base64.decode(raw, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
} catch (_: Throwable) {
    null
}

internal fun decodeFileBitmap(path: String): ImageBitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > MAX_IMAGE_DIMENSION ||
        bounds.outHeight / sample > MAX_IMAGE_DIMENSION
    ) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
} catch (_: Throwable) {
    null
}

internal fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%d:%02d".format(safe / 60, safe % 60)
}

internal fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    return "%.1f MB".format(kb / 1024.0)
}

@Composable
internal fun messageTime(timestamp: Long): String {
    val context = LocalContext.current
    return remember(timestamp) {
        if (timestamp <= 0) {
            ""
        } else {
            DateFormat.getTimeFormat(context).format(Date(timestamp * 1000))
        }
    }
}

@Composable
internal fun dayChipLabel(timestamp: Long): String {
    val context = LocalContext.current
    return remember(timestamp) {
        if (timestamp <= 0L) return@remember "Today"
        val messageDay = Calendar.getInstance().apply { timeInMillis = timestamp * 1000 }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        when {
            sameDay(messageDay, today) -> "Today"
            sameDay(messageDay, yesterday) -> "Yesterday"
            else -> DateFormat.getMediumDateFormat(context).format(Date(timestamp * 1000))
        }
    }
}

private fun sameDay(first: Calendar, second: Calendar): Boolean =
    first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
        first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)

internal fun eventAge(timestampMs: Long): String {
    if (timestampMs <= 0L) return "—"
    return DateUtils.getRelativeTimeSpanString(
        timestampMs,
        System.currentTimeMillis(),
        DateUtils.SECOND_IN_MILLIS
    ).toString()
}

internal fun relativeTime(timestamp: Long): String {
    if (timestamp <= 0) return ""
    return DateUtils.getRelativeTimeSpanString(
        timestamp * 1000,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE
    ).toString()
}

internal fun chatPreviewText(raw: String): String {
    if (raw.length < 3 || !raw.startsWith("[") || !raw.endsWith("]")) return raw
    return typeLabel(raw.substring(1, raw.length - 1))
}

internal fun searchSnippet(body: String, query: String, maxLength: Int = 90): String {
    val text = body.replace(Regex("\\s+"), " ").trim()
    if (text.length <= maxLength) return text
    val index = text.indexOf(query, ignoreCase = true)
    if (index < 0) return text.take(maxLength).trimEnd() + "…"
    val start = (index - maxLength / 3).coerceAtLeast(0)
    val end = (start + maxLength).coerceAtMost(text.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < text.length) "…" else ""
    return prefix + text.substring(start, end).trim() + suffix
}

internal fun highlightedText(text: String, query: String): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val index = text.indexOf(needle, cursor, ignoreCase = true)
            if (index < 0) {
                append(text.substring(cursor))
                break
            }
            append(text.substring(cursor, index))
            withStyle(
                SpanStyle(
                    background = Mint,
                    color = Ink,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(text.substring(index, index + needle.length))
            }
            cursor = index + needle.length
        }
    }
}

internal fun typeLabel(type: String): String = when (type) {
    "chat" -> "[Message]"
    "image" -> "[Photo]"
    "video" -> "[Video]"
    "ptt" -> "[Voice message]"
    "audio" -> "[Audio]"
    "document" -> "[Document]"
    "sticker" -> "[Sticker]"
    "gif" -> "[GIF]"
    "ptv" -> "[Video message]"
    "album" -> "[Album]"
    "location" -> "[Location]"
    "vcard" -> "[Contact]"
    "call_log" -> "[Call]"
    "gp2" -> "[Group update]"
    "e2e_notification" -> "[Security notice]"
    "notification" -> "[Notification]"
    else -> "[$type]"
}

internal fun statusLabel(state: String, hasQr: Boolean, linked: Boolean): String = when {
    hasQr -> "waiting for QR scan"
    state == "stopped" -> "stopped"
    state == "starting" -> "starting…"
    linked -> "linked"
    state == "loading" -> "loading WhatsApp Web…"
    state == "page-started" -> "loading WhatsApp Web…"
    state.startsWith("loaded") -> "WhatsApp Web loaded"
    else -> state
}
