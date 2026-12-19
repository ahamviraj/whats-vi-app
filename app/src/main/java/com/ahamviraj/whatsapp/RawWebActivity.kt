package com.ahamviraj.whatsapp

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.ahamviraj.whatsapp.engine.EngineProcess
import com.ahamviraj.whatsapp.engine.EngineService
import com.ahamviraj.whatsapp.ui.ConfigureStatusBars
import com.ahamviraj.whatsapp.ui.theme.Card
import com.ahamviraj.whatsapp.ui.theme.Green
import com.ahamviraj.whatsapp.ui.theme.Ink
import com.ahamviraj.whatsapp.ui.theme.Line
import com.ahamviraj.whatsapp.ui.theme.Muted
import com.ahamviraj.whatsapp.ui.theme.Paper
import com.ahamviraj.whatsapp.ui.theme.WhatsViTheme

class RawWebActivity : ComponentActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val engineWebView = mutableStateOf<WebView?>(null)
    private val status = mutableStateOf("Starting engine…")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val webView = engineWebView.value
                    if (webView != null && webView.canGoBack()) {
                        webView.goBack()
                    } else {
                        finish()
                    }
                }
            }
        )
        setContent {
            WhatsViTheme {
                ConfigureStatusBars(useDarkIcons = true)
                RawWebScreen(
                    webView = engineWebView.value,
                    status = status.value,
                    onClose = ::finish,
                    onReload = { engineWebView.value?.reload() }
                )
            }
        }
        connectEngine()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        val webView = engineWebView.value
        if (webView != null) {
            (webView.parent as? ViewGroup)?.removeView(webView)
            EngineProcess.service?.restoreHiddenViewport()
        }
        engineWebView.value = null
        super.onDestroy()
    }

    private fun connectEngine() {
        EngineProcess.service?.activeWebView()?.let {
            engineWebView.value = it
            return
        }

        status.value = "Starting engine…"
        ContextCompat.startForegroundService(this, Intent(this, EngineService::class.java))
        val startedAt = SystemClock.uptimeMillis()
        val poll = object : Runnable {
            override fun run() {
                val webView = EngineProcess.service?.activeWebView()
                if (webView != null) {
                    engineWebView.value = webView
                    status.value = ""
                    return
                }
                if (SystemClock.uptimeMillis() - startedAt > ENGINE_WAIT_MS) {
                    status.value = "Engine is not ready yet. Close and try again."
                    return
                }
                handler.postDelayed(this, ENGINE_POLL_MS)
            }
        }
        handler.post(poll)
    }

    @Composable
    private fun RawWebScreen(
        webView: WebView?,
        status: String,
        onClose: () -> Unit,
        onReload: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Paper)
        ) {
            Surface(color = Card, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Ink)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "web.whatsapp.com",
                            style = MaterialTheme.typography.titleSmall,
                            color = Ink
                        )
                        Text(
                            text = "Raw WhatsApp Web",
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted
                        )
                    }
                    IconButton(onClick = onReload, enabled = webView != null) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = Green)
                    }
                }
            }
            HorizontalDivider(color = Line)
            if (webView == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = Green)
                        Text(text = status, style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                }
            } else {
                EngineWebHost(
                    webView = webView,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }

    @Composable
    private fun EngineWebHost(webView: WebView, modifier: Modifier) {
        AndroidView(
            factory = { context ->
                FrameLayout(context).apply {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    addView(
                        webView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            update = { container ->
                if (webView.parent !== container) {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    container.addView(
                        webView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            modifier = modifier
        )
    }

    private companion object {
        const val ENGINE_WAIT_MS = 30_000L
        const val ENGINE_POLL_MS = 300L
    }
}
