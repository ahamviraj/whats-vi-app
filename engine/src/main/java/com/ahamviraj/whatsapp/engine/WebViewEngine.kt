package com.ahamviraj.whatsapp.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import androidx.core.content.ContextCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.Profile
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ahamviraj.whatsapp.core.WaviConstants
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns the hidden WhatsApp Web [WebView].
 *
 * The WebView is intentionally **never attached to a window**. Chromium treats a
 * never-attached, non-paused WebView as visible, so its timers and WebSocket
 * events keep running while the app is in the background.
 */
@SuppressLint("SetJavaScriptEnabled")
internal class WebViewEngine(
    private val context: Context,
    private val onState: (String) -> Unit,
    private val onQr: (String?) -> Unit,
    private val onStoreEvent: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var started = false
    private var lastQr: String? = null
    private var crossOriginIsolationEnabled = false
    private val outgoingUploads = ConcurrentHashMap<String, OutgoingUpload>()

    private val probeRunnable = object : Runnable {
        override fun run() {
            val self = this
            val wv = webView ?: return
            val url = wv.url
            if (url == null || !url.startsWith(WaviConstants.WHATSAPP_WEB_URL)) {
                mainHandler.postDelayed(self, PROBE_RETRY_MS)
                return
            }
            wv.evaluateJavascript(PROBE_CHECK_JS) { result ->
                Log.i(TAG, "Probe check=$result url=${wv.url}")
                if (webView === wv && result != "true") {
                    injectProbe(wv)
                }
            }
            wv.evaluateJavascript(StoreScript.CHECK_JS) { result ->
                if (webView === wv && result != "true") {
                    injectStore(wv)
                }
            }
            mainHandler.postDelayed(self, PROBE_RETRY_MS)
        }
    }

    /**
     * Polls the login QR from the page. WhatsApp Web exposes the QR payload as the
     * `data-ref` attribute of a `[data-ref]` element. The UI renders it natively, so
     * only the payload string crosses the process boundary.
     */
    private val qrRunnable = object : Runnable {
        override fun run() {
            val self = this
            val wv = webView ?: return
            if (wv.url?.startsWith(WaviConstants.WHATSAPP_WEB_URL) == true) {
                wv.evaluateJavascript(QR_JS) { raw ->
                    if (webView === wv) {
                        val qr = parseQr(raw)
                        if (qr != lastQr) {
                            lastQr = qr
                            if (qr == null) {
                                Log.i(TAG, "QR cleared")
                            } else {
                                Log.i(TAG, "QR available (length=${qr.length})")
                            }
                            onQr(qr)
                        }
                    }
                }
            }
            mainHandler.postDelayed(self, QR_POLL_MS)
        }
    }

    fun viewForDisplay(): WebView? = webView

    fun restoreHiddenViewport() {
        if (webView == null) return
        // Chromium marks a detached WebView as hidden for good. Recreate it so the
        // engine returns to its never-attached (visible) state; cookies keep the session.
        Log.i(TAG, "Recreating engine WebView after raw display")
        scheduleRecreate()
    }

    fun start() {
        if (started) return
        started = true
        create()
    }

    fun stop() {
        started = false
        outgoingUploads.clear()
        mainHandler.removeCallbacksAndMessages(null)
        destroy()
        CookieManager.getInstance().flush()
    }

    /** Asks the page for a fresh chat snapshot (used by "Sync now"). */
    fun requestSnapshot() {
        webView?.evaluateJavascript(
            "window.__WAVI_SNAPSHOT__ && window.__WAVI_SNAPSHOT__()",
            null
        )
    }

    /** Asks the page for the latest chat lists / labels snapshot. */
    fun requestChatLists(): Boolean = callJs("window.__WAVI_CHAT_LISTS__")

    /** Asks the page for the most recent messages of one chat. */
    fun requestChatSnapshot(chatId: String, limit: Int = 200) {
        val arg = JSONObject.quote(chatId)
        webView?.evaluateJavascript(
            "window.__WAVI_SNAPSHOT__ && window.__WAVI_SNAPSHOT__($arg, $limit)",
            null
        )
    }

    /** Reads the signed-in user's own profile from the page store. */
    fun requestProfile(): Boolean = callJs("window.__WAVI_PROFILE_GET__")

    fun setProfileName(name: String, requestId: String = ""): Boolean =
        callJs(
            "window.__WAVI_PROFILE_SET_NAME__",
            JSONObject.quote(name),
            JSONObject.quote(requestId)
        )

    fun setProfileAbout(about: String, emoji: String, requestId: String = ""): Boolean =
        callJs(
            "window.__WAVI_PROFILE_SET_ABOUT__",
            JSONObject.quote(about),
            JSONObject.quote(emoji),
            JSONObject.quote(requestId)
        )

    /**
     * Sends a local image to the page, which crops it to a square and uploads it
     * as the signed-in user's profile picture.
     */
    fun setProfilePhoto(file: File, requestId: String = ""): Boolean {
        val wv = webView ?: return false
        val url = registerUpload(file) ?: return false
        val js = "window.__WAVI_PROFILE_SET_PHOTO__ && " +
            "window.__WAVI_PROFILE_SET_PHOTO__(" +
            "${JSONObject.quote(url)},${JSONObject.quote(requestId)})"
        wv.evaluateJavascript(js, null)
        return true
    }

    /** Uploads a local image as the avatar of a group. */
    fun setGroupPhoto(
        chatId: String,
        file: File,
        requestId: String = ""
    ): Boolean {
        val wv = webView ?: return false
        val url = registerUpload(file) ?: return false
        val js = "window.__WAVI_GROUP_SET_PHOTO__ && " +
            "window.__WAVI_GROUP_SET_PHOTO__(" +
            "${JSONObject.quote(url)},${JSONObject.quote(chatId)}," +
            "${JSONObject.quote(requestId)})"
        wv.evaluateJavascript(js, null)
        return true
    }

    private fun registerUpload(file: File): String? {
        if (!file.isFile || file.length() <= 0L) return null
        cleanupUploads()
        val token = UUID.randomUUID().toString()
        val mimeType = URLConnection.guessContentTypeFromName(file.name)
            ?.takeIf { it.startsWith("image/") }
            ?: "image/jpeg"
        outgoingUploads[token] = OutgoingUpload(
            file = file,
            mimeType = mimeType,
            expiresAt = System.currentTimeMillis() + UPLOAD_TTL_MS
        )
        return "https://$UPLOAD_HOST$UPLOAD_PATH$token"
    }

    fun deleteProfilePhoto(requestId: String = ""): Boolean =
        callJs("window.__WAVI_PROFILE_DELETE_PHOTO__", JSONObject.quote(requestId))

    /** Unlinks this device through WhatsApp Web's own logout flow. */
    fun logout(): Boolean = callJs("window.__WAVI_LOGOUT__")

    /** Reads fresh contact/group/community/channel metadata from the page store. */
    fun requestChatDetail(chatId: String, requestId: String = ""): Boolean =
        callJs(
            "window.__WAVI_CHAT_DETAIL__",
            JSONObject.quote(chatId),
            JSONObject.quote(requestId)
        )

    /** Runs a chat or group action through WhatsApp Web's own action modules. */
    fun chatAction(
        action: String,
        chatId: String,
        requestId: String = "",
        memberIds: String = "",
        subject: String = "",
        description: String = ""
    ): Boolean =
        callJs(
            "window.__WAVI_CHAT_ACTION__",
            JSONObject.quote(action),
            JSONObject.quote(chatId),
            JSONObject.quote(requestId),
            JSONObject.quote(memberIds),
            JSONObject.quote(subject),
            JSONObject.quote(description)
        )

    /** Resolves a phone number/username to a chat and opens it. */
    fun startChat(phone: String, mode: String, requestId: String = ""): Boolean =
        callJs(
            "window.__WAVI_START_CHAT__",
            JSONObject.quote(phone),
            JSONObject.quote(mode),
            JSONObject.quote(requestId)
        )

    /** Creates a new group with the given subject and participants. */
    fun createGroup(subject: String, memberIds: String, requestId: String = ""): Boolean =
        callJs(
            "window.__WAVI_CREATE_GROUP__",
            JSONObject.quote(subject),
            JSONObject.quote(memberIds),
            JSONObject.quote(requestId)
        )

    /**
     * Wipes the linked session from this WebView and reloads WhatsApp Web so the
     * login QR can be shown again.
     */
    fun clearSessionAndReload() {
        mainHandler.post {
            outgoingUploads.clear()
            val wv = webView ?: return@post
            try {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear cookies", t)
            }
            try {
                WebStorage.getInstance().deleteAllData()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear web storage", t)
            }
            try {
                WebViewDatabase.getInstance(context).clearFormData()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear form data", t)
            }
            try {
                wv.clearCache(true)
                wv.clearHistory()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear WebView cache", t)
            }
            Log.i(TAG, "Session cleared; reloading WhatsApp Web")
            scheduleRecreate()
        }
    }

    /** Sends a text message through the page's own send pipeline. */
    fun sendText(
        chatId: String,
        text: String,
        quotedMessageId: String = "",
        requestId: String = ""
    ): Boolean {
        val wv = webView ?: return false
        val chatArg = JSONObject.quote(chatId)
        val textArg = JSONObject.quote(text)
        val quoteArg = JSONObject.quote(quotedMessageId)
        val requestArg = JSONObject.quote(requestId)
        wv.evaluateJavascript(
            "window.__WAVI_SEND_TEXT__ && " +
                "window.__WAVI_SEND_TEXT__($chatArg, $textArg, $quoteArg, $requestArg)",
            null
        )
        return true
    }

    fun forwardMessage(chatId: String, messageId: String, targetChatId: String): Boolean =
        callJs(
            "window.__WAVI_FORWARD_MESSAGE__",
            JSONObject.quote(chatId),
            JSONObject.quote(messageId),
            JSONObject.quote(targetChatId)
        )

    fun reactToMessage(chatId: String, messageId: String, reaction: String): Boolean =
        callJs(
            "window.__WAVI_REACT_MESSAGE__",
            JSONObject.quote(chatId),
            JSONObject.quote(messageId),
            JSONObject.quote(reaction)
        )

    fun deleteMessage(chatId: String, messageId: String, forEveryone: Boolean): Boolean =
        callJs(
            "window.__WAVI_DELETE_MESSAGE__",
            JSONObject.quote(chatId),
            JSONObject.quote(messageId),
            forEveryone.toString()
        )

    /** Marks one chat as read in WhatsApp and refreshes the local unread snapshot. */
    fun markChatRead(chatId: String): Boolean =
        callJs("window.__WAVI_MARK_READ__", JSONObject.quote(chatId))

    /**
     * Sends a local file through the page's own upload pipeline.
     *
     * The file is served to the page through a one-shot, tokenized loopback URL
     * instead of embedding it in JavaScript. This keeps memory bounded for large
     * photos, documents, and voice notes.
     */
    fun sendMedia(
        chatId: String,
        file: File,
        mimeType: String,
        fileName: String,
        caption: String,
        asVoiceNote: Boolean,
        asDocument: Boolean,
        requestId: String = ""
    ): Boolean {
        val wv = webView ?: return false
        if (chatId.isBlank() || !file.isFile || file.length() <= 0L) return false
        cleanupUploads()
        val token = UUID.randomUUID().toString()
        outgoingUploads[token] = OutgoingUpload(
            file = file,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            expiresAt = System.currentTimeMillis() + UPLOAD_TTL_MS
        )
        val url = "https://$UPLOAD_HOST$UPLOAD_PATH$token"
        val js = "window.__WAVI_SEND_MEDIA__ && window.__WAVI_SEND_MEDIA__(" +
            "${JSONObject.quote(chatId)}," +
            "${JSONObject.quote(url)}," +
            "${JSONObject.quote(mimeType)}," +
            "${JSONObject.quote(fileName)}," +
            "${JSONObject.quote(caption)}," +
            "$asVoiceNote,$asDocument,${JSONObject.quote(requestId)})"
        wv.evaluateJavascript(js, null)
        return true
    }

    /** Downloads and decrypts one media message through the page's own pipeline. */
    fun downloadMedia(chatId: String, messageId: String, requestId: String = ""): Boolean {
        val wv = webView ?: return false
        val chatArg = JSONObject.quote(chatId)
        val messageArg = JSONObject.quote(messageId)
        val requestArg = JSONObject.quote(requestId)
        wv.evaluateJavascript(
            "window.__WAVI_DOWNLOAD_MEDIA__ && " +
                "window.__WAVI_DOWNLOAD_MEDIA__($chatArg, $messageArg, $requestArg)",
            null
        )
        return true
    }

    fun startCall(chatId: String, video: Boolean): Boolean =
        callJs("window.__WAVI_CALL_START__", JSONObject.quote(chatId), video.toString())

    fun acceptCall(): Boolean = callJs("window.__WAVI_CALL_ACCEPT__")

    fun rejectCall(): Boolean = callJs("window.__WAVI_CALL_REJECT__")

    fun endCall(): Boolean = callJs("window.__WAVI_CALL_END__")

    fun setCallMuted(muted: Boolean): Boolean =
        callJs("window.__WAVI_CALL_MUTE__", muted.toString())

    private fun callJs(name: String, vararg args: String): Boolean {
        val wv = webView ?: return false
        val call = "$name && $name(${args.joinToString(",")})"
        wv.evaluateJavascript(call, null)
        return true
    }

    private fun create() {
        if (!started) return
        try {
            val wv = WebView(context)
            configure(wv)
            webView = wv
            onState("loading")
            Log.i(TAG, "WebView created; loading ${WaviConstants.WHATSAPP_WEB_URL}")
            wv.loadUrl(WaviConstants.WHATSAPP_WEB_URL)
            mainHandler.postDelayed(probeRunnable, PROBE_INITIAL_DELAY_MS)
            mainHandler.postDelayed(qrRunnable, QR_INITIAL_DELAY_MS)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to create WebView", t)
            started = false
            onState("failed: ${t.message}")
        }
    }

    private fun configure(wv: WebView) {
        configureCrossOriginIsolation(wv)
        with(wv.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = false
            userAgentString = desktopUserAgent()
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }

        wv.setBackgroundColor(Color.TRANSPARENT)
        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        if (isDebuggable()) {
            WebView.setWebContentsDebuggingEnabled(true)
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(
                wv,
                WaviConstants.BRIDGE_NAME,
                setOf(WaviConstants.WHATSAPP_ORIGIN),
                object : WebViewCompat.WebMessageListener {
                    override fun onPostMessage(
                        view: WebView,
                        message: WebMessageCompat,
                        sourceOrigin: Uri,
                        isMainFrame: Boolean,
                        replyProxy: JavaScriptReplyProxy
                    ) {
                        if (!isMainFrame) return
                        message.data?.let(onStoreEvent)
                    }
                }
            )
        } else {
            Log.w(TAG, "WebMessageListener unsupported; store bridge disabled")
        }

        // A never-attached WebView needs a size to behave like a real viewport.
        wv.measure(
            View.MeasureSpec.makeMeasureSpec(VIEWPORT_WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(VIEWPORT_HEIGHT, View.MeasureSpec.EXACTLY)
        )
        wv.layout(0, 0, VIEWPORT_WIDTH, VIEWPORT_HEIGHT)

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (request == null) return null
                serveOutgoingUpload(request)?.let { return it }
                if (!crossOriginIsolationEnabled) return null
                if (!request.isForMainFrame) return null
                if (request.method != "GET") return null
                if (!request.url.toString().startsWith(WaviConstants.WHATSAPP_ORIGIN)) return null
                return fetchMainDocumentWithIsolation(request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                return handleNavigation(url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                Log.i(TAG, "onPageStarted url=$url")
                onState("page-started")
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                Log.i(TAG, "onPageFinished url=$url title=${view?.title}")
                onState("loaded: ${view?.title}")
                injectProbe(view)
                injectStore(view)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    Log.e(
                        TAG,
                        "Main-frame error ${error?.errorCode} ${error?.description} for ${request.url}"
                    )
                    onState("error: ${error?.description}")
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                Log.e(TAG, "Render process gone (didCrash=${detail?.didCrash()}); recreating")
                onState("renderer-gone")
                scheduleRecreate()
                return true
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                if (!isWhatsAppOrigin(request.origin)) {
                    Log.w(TAG, "Denying WebView media permission: unexpected origin")
                    request.deny()
                    return
                }
                val resources = request.resources
                if (resources.isEmpty()) {
                    Log.w(TAG, "Denying WebView media permission: no resources requested")
                    request.deny()
                    return
                }
                val allowed = resources.all { resource ->
                    when (resource) {
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> hasPermission(
                            Manifest.permission.RECORD_AUDIO
                        )
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> hasPermission(
                            Manifest.permission.CAMERA
                        )
                        else -> false
                    }
                }
                if (allowed) {
                    Log.i(TAG, "Granting WebView media permission: ${resources.joinToString()}")
                    request.grant(resources)
                } else {
                    Log.w(TAG, "Denying WebView media permission: ${resources.joinToString()}")
                    request.deny()
                }
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                Log.i(TAG, "JS ${consoleMessage?.messageLevel()}: ${consoleMessage?.message()}")
                return true
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress % 10 == 0) Log.i(TAG, "Progress $newProgress")
                if (newProgress == 100) Log.i(TAG, "Page progress complete")
            }
        }
    }

    private fun serveOutgoingUpload(request: WebResourceRequest): WebResourceResponse? {
        val url = request.url
        if (!UPLOAD_HOST.equals(url.host, ignoreCase = true)) return null
        val path = url.path.orEmpty()
        if (!path.startsWith(UPLOAD_PATH)) return null
        if (request.method != "GET") {
            return uploadResponse(405, "Method Not Allowed", "text/plain", ByteArray(0))
        }
        val token = path.removePrefix(UPLOAD_PATH).substringBefore('/')
        val upload = outgoingUploads.remove(token)
        if (upload == null ||
            upload.expiresAt < System.currentTimeMillis() ||
            !upload.file.isFile
        ) {
            return uploadResponse(404, "Not Found", "text/plain", ByteArray(0))
        }
        return try {
            WebResourceResponse(
                upload.mimeType,
                null,
                200,
                "OK",
                uploadHeaders(upload.file.length()),
                FileInputStream(upload.file)
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to serve outgoing upload", t)
            null
        }
    }

    private fun uploadResponse(
        status: Int,
        reason: String,
        mimeType: String,
        body: ByteArray
    ): WebResourceResponse = WebResourceResponse(
        mimeType,
        "UTF-8",
        status,
        reason,
        uploadHeaders(body.size.toLong()),
        ByteArrayInputStream(body)
    )

    private fun uploadHeaders(length: Long): Map<String, String> = mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Access-Control-Allow-Methods" to "GET, OPTIONS",
        "Access-Control-Allow-Headers" to "*",
        "Cache-Control" to "no-store",
        "Cross-Origin-Resource-Policy" to "cross-origin",
        "Content-Length" to length.toString()
    )

    private fun cleanupUploads() {
        val now = System.currentTimeMillis()
        outgoingUploads.entries.removeAll { it.value.expiresAt < now }
    }

    private fun configureCrossOriginIsolation(wv: WebView) {
        crossOriginIsolationEnabled = false
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            Log.w(TAG, "Multi-profile WebView unsupported; calling remains gated")
            return
        }
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.CROSS_ORIGIN_ISOLATED_ALLOWLIST)) {
            Log.w(
                TAG,
                "Cross-origin isolation allowlist unsupported; update the WebView provider"
            )
            return
        }
        try {
            WebViewCompat.setProfile(wv, Profile.DEFAULT_PROFILE_NAME)
            val profile = WebViewCompat.getProfile(wv)
            profile.setCrossOriginIsolatedAllowlist(setOf(WaviConstants.WHATSAPP_ORIGIN))
            crossOriginIsolationEnabled = true
            Log.i(
                TAG,
                "Cross-origin isolation allowlisted for ${WaviConstants.WHATSAPP_ORIGIN}"
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to enable cross-origin isolation", t)
        }
    }

    private fun fetchMainDocumentWithIsolation(
        request: WebResourceRequest
    ): WebResourceResponse? {
        var current = URL(request.url.toString())
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            var connection: HttpURLConnection? = null
            try {
                connection = (current.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = DOCUMENT_CONNECT_TIMEOUT_MS
                    readTimeout = DOCUMENT_READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", desktopUserAgent())
                    setRequestProperty("Accept", "text/html,application/xhtml+xml")
                    setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag())
                    setRequestProperty("Accept-Encoding", "identity")
                    request.requestHeaders.forEach { (key, value) ->
                        val lower = key.lowercase(Locale.US)
                        if (lower !in REQUEST_HEADERS_SKIPPED) {
                            setRequestProperty(key, value)
                        }
                    }
                    ensureRequestHeader("Sec-Fetch-Dest", "document")
                    ensureRequestHeader("Sec-Fetch-Mode", "navigate")
                    ensureRequestHeader("Sec-Fetch-Site", "none")
                    ensureRequestHeader("Sec-Fetch-User", "?1")
                    ensureRequestHeader("Upgrade-Insecure-Requests", "1")
                }
                CookieManager.getInstance().getCookie(current.toString())
                    ?.takeIf { it.isNotBlank() }
                    ?.let { connection.setRequestProperty("Cookie", it) }

                val status = connection.responseCode
                if (status in 300..399) {
                    val location = connection.getHeaderField("Location")
                    Log.i(TAG, "Document fetch redirect status=$status location=$location")
                    if (location.isNullOrBlank()) return null
                    current = URL(current, location)
                    redirects++
                    continue
                }
                if (status !in 200..299) {
                    Log.w(TAG, "Document fetch rejected status=$status url=$current")
                    return null
                }

                val bytes = connection.inputStream.use { it.readLimited(MAX_DOCUMENT_BYTES) }
                if (bytes == null) {
                    Log.w(TAG, "Document fetch too large url=$current")
                    return null
                }
                forwardCookies(current, connection)
                val contentType = connection.contentType ?: "text/html"
                val mime = contentType.substringBefore(';').trim().ifBlank { "text/html" }
                val encoding = Regex("charset=([^;]+)", RegexOption.IGNORE_CASE)
                    .find(contentType)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
                    ?.trim('"')
                    ?: "UTF-8"
                val headers = mutableMapOf<String, String>()
                connection.headerFields.forEach { (name, values) ->
                    if (name.isNullOrBlank() || values.isNullOrEmpty()) return@forEach
                    val lower = name.lowercase(Locale.US)
                    if (lower !in RESPONSE_HEADERS_SKIPPED) {
                        headers[name] = values.joinToString(", ")
                    }
                }
                headers["Document-Isolation-Policy"] = "isolate-and-require-corp"
                Log.i(TAG, "Serving isolated main document status=$status bytes=${bytes.size}")
                return WebResourceResponse(
                    mime,
                    encoding,
                    status,
                    connection.responseMessage ?: "",
                    headers,
                    ByteArrayInputStream(bytes)
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Isolated document fetch failed for $current", t)
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    private fun HttpURLConnection.ensureRequestHeader(name: String, value: String) {
        if (getRequestProperty(name).isNullOrBlank()) setRequestProperty(name, value)
    }

    private fun forwardCookies(url: URL, connection: HttpURLConnection) {
        val cookieManager = CookieManager.getInstance()
        connection.headerFields
            .entries
            .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
            .flatMap { it.value.orEmpty() }
            .forEach { cookie -> cookieManager.setCookie(url.toString(), cookie) }
        cookieManager.flush()
    }

    private fun InputStream.readLimited(limit: Int): ByteArray? {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun isWhatsAppOrigin(origin: Uri): Boolean {
        val expected = Uri.parse(WaviConstants.WHATSAPP_ORIGIN)
        return origin.scheme.equals(expected.scheme, ignoreCase = true) &&
            origin.host.equals(expected.host, ignoreCase = true)
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED

    private fun handleNavigation(uri: Uri): Boolean {
        val host = uri.host ?: return true
        val isWhatsApp = host == "web.whatsapp.com" ||
            host.endsWith(".whatsapp.com") ||
            host.endsWith(".whatsapp.net") ||
            host.endsWith(".fbcdn.net") ||
            host.endsWith(".facebook.com")
        if (isWhatsApp) return false
        Log.i(TAG, "Blocking external navigation: $uri")
        return true
    }

    private fun injectProbe(view: WebView?) {
        view?.evaluateJavascript(PROBE_JS, null)
    }

    private fun injectStore(view: WebView?) {
        view?.evaluateJavascript(StoreScript.INJECT_JS, null)
    }

    private fun scheduleRecreate() {
        mainHandler.post {
            destroy()
            mainHandler.postDelayed({ create() }, RECREATE_DELAY_MS)
        }
    }

    private fun destroy() {
        mainHandler.removeCallbacks(probeRunnable)
        mainHandler.removeCallbacks(qrRunnable)
        if (lastQr != null) {
            lastQr = null
            onQr(null)
        }
        val wv = webView ?: return
        webView = null
        try {
            wv.loadUrl("about:blank")
            wv.stopLoading()
            wv.webViewClient = WebViewClient()
            wv.destroy()
        } catch (t: Throwable) {
            Log.w(TAG, "Error destroying WebView", t)
        }
    }

    private fun parseQr(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return try {
            (JSONTokener(raw).nextValue() as? String)?.takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse QR payload", t)
            null
        }
    }

    private fun desktopUserAgent(): String {
        val default = WebSettings.getDefaultUserAgent(context)
        val major = Regex("Chrome/(\\d+)").find(default)?.groupValues?.getOrNull(1)
            ?: return WaviConstants.DESKTOP_USER_AGENT
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
    }

    private fun isDebuggable(): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private data class OutgoingUpload(
        val file: File,
        val mimeType: String,
        val expiresAt: Long
    )

    private companion object {
        const val TAG = "WebViewEngine"
        const val VIEWPORT_WIDTH = 1080
        const val VIEWPORT_HEIGHT = 1920
        const val RECREATE_DELAY_MS = 2_000L
        const val PROBE_INITIAL_DELAY_MS = 5_000L
        const val PROBE_RETRY_MS = 10_000L
        const val QR_INITIAL_DELAY_MS = 3_000L
        const val QR_POLL_MS = 2_000L

        const val UPLOAD_HOST = "wavi.whatsapp.net"
        const val UPLOAD_PATH = "/upload/"
        const val UPLOAD_TTL_MS = 120_000L

        const val MAX_REDIRECTS = 5
        const val MAX_DOCUMENT_BYTES = 20 * 1024 * 1024
        const val DOCUMENT_CONNECT_TIMEOUT_MS = 15_000
        const val DOCUMENT_READ_TIMEOUT_MS = 20_000

        val REQUEST_HEADERS_SKIPPED = setOf(
            "host",
            "cookie",
            "user-agent",
            "accept-encoding",
            "content-length"
        )

        val RESPONSE_HEADERS_SKIPPED = setOf(
            "content-length",
            "content-encoding",
            "transfer-encoding",
            "connection",
            "keep-alive",
            "set-cookie"
        )

        const val PROBE_CHECK_JS = "(function(){return !!window.__WAVI_PROBE__;})()"

        const val QR_JS =
            "(function(){var e=document.querySelector('[data-ref]');" +
                "return e?e.getAttribute('data-ref'):'';})()"

        val PROBE_JS = """
            (function() {
              if (window.__WAVI_PROBE__) { return; }
              window.__WAVI_PROBE__ = true;

              function snapshot() {
                var body = document.body;
                var canvases = document.querySelectorAll('canvas');
                return {
                  url: location.href,
                  title: document.title,
                  readyState: document.readyState,
                  hasRequire: typeof window.require,
                  hasStore: !!window.Store,
                  visibility: document.visibilityState,
                  canvasCount: canvases.length,
                  hasQrRef: !!document.querySelector('[data-ref]'),
                  hasQrTestId: !!document.querySelector('[data-testid="qrcode"]'),
                  htmlLength: body ? body.innerHTML.length : 0,
                  docLength: document.documentElement ? document.documentElement.outerHTML.length : 0,
                  scripts: document.querySelectorAll('script').length,
                  iframes: document.querySelectorAll('iframe').length,
                  perf: Math.round(performance.now())
                };
              }

              console.log('WAVI_PROBE ' + JSON.stringify(snapshot()));

              setInterval(function() {
                console.log('WAVI_ALIVE ' + Date.now()
                  + ' visibility=' + document.visibilityState
                  + ' focus=' + document.hasFocus());
              }, 30000);

              setInterval(function() {
                console.log('WAVI_STATE ' + JSON.stringify(snapshot()));
              }, 60000);
            })();
        """.trimIndent()
    }
}
