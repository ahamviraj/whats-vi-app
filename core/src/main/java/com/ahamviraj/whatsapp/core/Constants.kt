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

    const val EXTRA_OPEN_CHAT_ID = "com.ahamviraj.whatsapp.extra.OPEN_CHAT_ID"

    const val BRIDGE_NAME = "WaviBridge"
}
