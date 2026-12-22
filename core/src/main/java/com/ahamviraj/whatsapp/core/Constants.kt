package com.ahamviraj.whatsapp.core

object WaviConstants {
    const val WHATSAPP_WEB_URL = "https://web.whatsapp.com/"
    const val WHATSAPP_ORIGIN = "https://web.whatsapp.com"

    /**
     * A plain desktop Chrome user agent. WhatsApp Web rejects user-agent strings that
     * carry extra tokens (for example an app name or "wv") and redirects mobile user
     * agents to /mobile/, so the engine must present a clean desktop Chrome UA.
     */
    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    const val ENGINE_NOTIFICATION_CHANNEL = "engine_status"
    const val ENGINE_NOTIFICATION_ID = 1001

    const val MESSAGES_NOTIFICATION_CHANNEL = "messages"
    const val MESSAGES_NOTIFICATION_GROUP = "messages"
    const val MESSAGES_NOTIFICATION_ID_BASE = 2000

    const val CALLS_NOTIFICATION_CHANNEL = "calls"
    const val CALLS_NOTIFICATION_ID = 3001

    const val EXTRA_OPEN_CHAT_ID = "com.ahamviraj.whatsapp.extra.OPEN_CHAT_ID"
    const val EXTRA_CALL_ACTION = "com.ahamviraj.whatsapp.extra.CALL_ACTION"
    const val EXTRA_CALL_ID = "com.ahamviraj.whatsapp.extra.CALL_ID"
    const val EXTRA_CALL_CHAT_ID = "com.ahamviraj.whatsapp.extra.CALL_CHAT_ID"
    const val EXTRA_CALL_PEER_NAME = "com.ahamviraj.whatsapp.extra.CALL_PEER_NAME"
    const val EXTRA_CALL_VIDEO = "com.ahamviraj.whatsapp.extra.CALL_VIDEO"

    const val CALL_ACTION_OPEN = "open"
    const val CALL_ACTION_START = "start"
    const val CALL_ACTION_ACCEPT = "accept"
    const val CALL_ACTION_REJECT = "reject"
    const val CALL_ACTION_END = "end"

    const val BRIDGE_NAME = "WaviBridge"

    const val PREF_NOTIFICATIONS = "wavi_notifications"
    const val PREF_MESSAGE_NOTIFICATIONS = "message_notifications"
    const val PREF_CALL_NOTIFICATIONS = "call_notifications"

    const val PREF_THEME = "wavi_theme"
    const val PREF_THEME_KEY = "theme_key"
}
