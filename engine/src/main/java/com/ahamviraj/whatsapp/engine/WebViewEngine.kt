package com.ahamviraj.whatsapp.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ahamviraj.whatsapp.core.WaviConstants
import org.json.JSONObject
import org.json.JSONTokener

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

    fun start() {
        if (started) return
        started = true
        create()
    }

    fun stop() {
        started = false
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

    /** Asks the page for the most recent messages of one chat. */
    fun requestChatSnapshot(chatId: String, limit: Int = 200) {
        val arg = JSONObject.quote(chatId)
        webView?.evaluateJavascript(
            "window.__WAVI_SNAPSHOT__ && window.__WAVI_SNAPSHOT__($arg, $limit)",
            null
        )
    }

    /** Sends a text message through the page's own send pipeline. */
    fun sendText(chatId: String, text: String): Boolean {
        val wv = webView ?: return false
        val chatArg = JSONObject.quote(chatId)
        val textArg = JSONObject.quote(text)
        wv.evaluateJavascript(
            "window.__WAVI_SEND_TEXT__ && window.__WAVI_SEND_TEXT__($chatArg, $textArg)",
            null
        )
        return true
    }

    /** Downloads and decrypts one media message through the page's own pipeline. */
    fun downloadMedia(chatId: String, messageId: String): Boolean {
        val wv = webView ?: return false
        val chatArg = JSONObject.quote(chatId)
        val messageArg = JSONObject.quote(messageId)
        wv.evaluateJavascript(
            "window.__WAVI_DOWNLOAD_MEDIA__ && " +
                "window.__WAVI_DOWNLOAD_MEDIA__($chatArg, $messageArg)",
            null
        )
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

    private companion object {
        const val TAG = "WebViewEngine"
        const val VIEWPORT_WIDTH = 1080
        const val VIEWPORT_HEIGHT = 1920
        const val RECREATE_DELAY_MS = 2_000L
        const val PROBE_INITIAL_DELAY_MS = 5_000L
        const val PROBE_RETRY_MS = 10_000L
        const val QR_INITIAL_DELAY_MS = 3_000L
        const val QR_POLL_MS = 2_000L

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
