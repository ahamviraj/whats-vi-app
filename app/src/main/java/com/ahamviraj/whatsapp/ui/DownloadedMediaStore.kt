package com.ahamviraj.whatsapp.ui

import android.content.Context
import java.io.File

/**
 * Remembers which chat messages already have media downloaded to local storage.
 * Message ids are globally unique across chats, so the map is keyed by message id.
 * Paths that no longer exist on disk are dropped on load and cleaned up in
 * SharedPreferences.
 */
internal object DownloadedMediaStore {
    private const val PREFS_NAME = "downloaded_media"

    fun load(context: Context): Map<String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.all
        if (stored.isEmpty()) return emptyMap()
        val valid = mutableMapOf<String, String>()
        var removedAny = false
        val editor = prefs.edit()
        for ((messageId, value) in stored) {
            val path = value as? String
            if (path != null && path.isNotBlank() && File(path).exists()) {
                valid[messageId] = path
            } else {
                editor.remove(messageId)
                removedAny = true
            }
        }
        if (removedAny) {
            editor.apply()
        }
        return valid
    }

    fun save(context: Context, messageId: String, path: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(messageId, path)
            .apply()
    }
}
