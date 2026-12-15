package com.kraftplay.openiptv.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kraftplay.openiptv.service.SharedPlayerManager
import com.kraftplay.openiptv.ui.CarOnScreenKeyboardDialog
import com.kraftplay.openiptv.ui.tr
import com.kraftplay.openiptv.util.VoiceInputHelper
import java.net.URLEncoder

/**
 * Configuration describing an embedded web video portal (e.g., YouTube, RuTube).
 */
data class EmbeddedWebAppConfig(
    val title: String,
    val homeUrl: String,
    val searchUrlPrefix: String,
    val icon: ImageVector,
    val iconTint: Color,
    val searchKeyboardDescription: String,
    val voiceSearchDescription: String,
    val homeDescription: String
)

/**
 * Reusable WebView screen with audio focus, fullscreen custom-view handling,
 * voice search, and Android Auto on-screen keyboard integration.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun EmbeddedWebPlayer(
    config: EmbeddedWebAppConfig,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var webView: WebView? by remember { mutableStateOf(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    var showKeyboardDialog by remember { mutableStateOf(false) }
    var keyboardInitialText by remember { mutableStateOf("") }
    var keyboardInputType by remember { mutableStateOf("text") }

    var customView: View? by remember { mutableStateOf(null) }
    var customViewCallback: WebChromeClient.CustomViewCallback? by remember { mutableStateOf(null) }

    DisposableEffect(Unit) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            ).build()
        audioManager?.requestAudioFocus(req)
        onDispose { audioManager?.abandonAudioFocusRequest(req) }
    }

    BackHandler {
        if (customView != null) {
            customViewCallback?.onCustomViewHidden()
            customView = null
            customViewCallback = null
        } else if (webView?.canGoBack() == true) {
            webView?.goBack()
        } else {
            SharedPlayerManager.stopPlayback()
            onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (customView != null) {
            AndroidView(
                factory = { customView!! },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = Color(0xFF181818),
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth().statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                SharedPlayerManager.stopPlayback()
                                onBack()
                            }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = tr("Назад к каналам"),
                                    tint = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = config.icon,
                                contentDescription = config.title,
                                tint = config.iconTint,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = config.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                keyboardInitialText = ""
                                keyboardInputType = "search"
                                showKeyboardDialog = true
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = config.searchKeyboardDescription,
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = {
                                VoiceInputHelper.startSpeechRecognition(
                                    context = context,
                                    onResult = { query ->
                                        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
                                        webView?.loadUrl("${config.searchUrlPrefix}$encoded")
                                    }
                                )
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = config.voiceSearchDescription,
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = { webView?.goBack() },
                                enabled = canGoBack
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = tr("Назад в браузере"),
                                    tint = if (canGoBack) Color.White else Color.Gray
                                )
                            }
                            IconButton(
                                onClick = { webView?.goForward() },
                                enabled = canGoForward
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = tr("Вперед в браузере"),
                                    tint = if (canGoForward) Color.White else Color.Gray
                                )
                            }
                            IconButton(onClick = { webView?.loadUrl(config.homeUrl) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = config.homeDescription,
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = { webView?.reload() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = tr("Обновить страницу"),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            isFocusable = true
                            isFocusableInTouchMode = true

                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.setSupportMultipleWindows(true)
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true

                            val defaultUa = settings.userAgentString.orEmpty()
                            settings.userAgentString = defaultUa
                                .replace("; wv", "")
                                .replace("Version/4.0 ", "")

                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onInputFocused(initialValue: String?, type: String?) {
                                        post {
                                            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                            imm?.hideSoftInputFromWindow(windowToken, 0)
                                            keyboardInitialText = initialValue.orEmpty()
                                            keyboardInputType = type?.takeIf { it.isNotBlank() } ?: "text"
                                            showKeyboardDialog = true
                                        }
                                    }
                                },
                                "CarBridge"
                            )

                            setOnTouchListener { v, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    v.requestFocus()
                                    postDelayed({
                                        loadUrl(
                                            "javascript:(function() {" +
                                                "  var el = document.activeElement;" +
                                                "  if (el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable || el.getAttribute('contenteditable') === 'true')) {" +
                                                "    window.__carLastFocusedInput = el;" +
                                                "    var val = el.value || el.innerText || '';" +
                                                "    var type = (el.getAttribute('type') || 'text').toLowerCase();" +
                                                "    var hint = ((el.name || '') + ' ' + (el.id || '') + ' ' + (el.autocomplete || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();" +
                                                "    if (type !== 'password' && type !== 'search' && /email|e-mail|mail|почт|identifier|login|логин/.test(hint)) type = 'email';" +
                                                "    else if (type !== 'password' && type !== 'email' && /search|поиск|query/.test(hint)) type = 'search';" +
                                                "    if (window.CarBridge) window.CarBridge.onInputFocused(val, type);" +
                                                "  }" +
                                                "})();"
                                        )
                                    }, 200)
                                }
                                false
                            }

                            fun injectFocusListener(v: WebView?) {
                                v?.evaluateJavascript(
                                    "(function() {" +
                                        "  if (window.__carInputListenerAdded) return;" +
                                        "  window.__carInputListenerAdded = true;" +
                                        "  document.addEventListener('focusin', function(e) {" +
                                        "    var el = e.target;" +
                                        "    if (el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable || el.getAttribute('contenteditable') === 'true')) {" +
                                        "      window.__carLastFocusedInput = el;" +
                                        "      var type = (el.getAttribute('type') || 'text').toLowerCase();" +
                                        "      var hint = ((el.name || '') + ' ' + (el.id || '') + ' ' + (el.autocomplete || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();" +
                                        "      if (type !== 'password' && type !== 'search' && /email|e-mail|mail|почт|identifier|login|логин/.test(hint)) type = 'email';" +
                                        "      else if (type !== 'password' && type !== 'email' && /search|поиск|query/.test(hint)) type = 'search';" +
                                        "      var val = el.value || el.innerText || '';" +
                                        "      if (window.CarBridge && typeof window.CarBridge.onInputFocused === 'function') {" +
                                        "        window.CarBridge.onInputFocused(val, type);" +
                                        "      }" +
                                        "    }" +
                                        "  }, true);" +
                                        "})();",
                                    null
                                )
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    injectFocusListener(view)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    injectFocusListener(view)
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?
                                ): Boolean {
                                    val newWebView = WebView(view!!.context).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                                                view.loadUrl(request?.url.toString())
                                                return true
                                            }
                                        }
                                    }
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                                    transport?.webView = newWebView
                                    resultMsg?.sendToTarget()
                                    return true
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    customView = view
                                    customViewCallback = callback
                                }

                                override fun onHideCustomView() {
                                    customViewCallback?.onCustomViewHidden()
                                    customView = null
                                    customViewCallback = null
                                }
                            }
                            loadUrl(config.homeUrl)
                            webView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (showKeyboardDialog) {
            val isPageInputMode = keyboardInputType != "search"
            CarOnScreenKeyboardDialog(
                initialText = keyboardInitialText,
                inputType = keyboardInputType,
                onDismiss = { showKeyboardDialog = false },
                onTextChange = { liveText ->
                    if (isPageInputMode) {
                        val safeText = liveText.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
                        webView?.evaluateJavascript(
                            "(function(val) {" +
                                "  var isIn = function(n) { return n && (n.tagName === 'INPUT' || n.tagName === 'TEXTAREA' || n.isContentEditable || n.getAttribute('contenteditable') === 'true' || (n.className && String(n.className).indexOf('input') !== -1) || n.getAttribute('role') === 'textbox'); };" +
                                "  var el = isIn(document.activeElement) ? document.activeElement : window.__carLastFocusedInput;" +
                                "  if (isIn(el)) {" +
                                "    if (el.isContentEditable) { el.innerText = val; } else {" +
                                "      var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;" +
                                "      var d = Object.getOwnPropertyDescriptor(proto, 'value');" +
                                "      if (d && d.set) d.set.call(el, val); else el.value = val;" +
                                "    }" +
                                "    el.dispatchEvent(new Event('input', { bubbles: true }));" +
                                "    el.dispatchEvent(new Event('change', { bubbles: true }));" +
                                "  }" +
                                "})('$safeText');",
                            null
                        )
                    }
                },
                onConfirm = { query ->
                    val safeText = query.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
                    val safeSearchPrefix = config.searchUrlPrefix.replace("'", "\\'")
                    val allowSearchFallback = !isPageInputMode
                    webView?.evaluateJavascript(
                        "(function(val, allowSearch) {" +
                            "  var isIn = function(n) { return n && (n.tagName === 'INPUT' || n.tagName === 'TEXTAREA' || n.isContentEditable || n.getAttribute('contenteditable') === 'true' || (n.className && String(n.className).indexOf('input') !== -1) || n.getAttribute('role') === 'textbox'); };" +
                            "  var el = isIn(document.activeElement) ? document.activeElement : window.__carLastFocusedInput;" +
                            "  if (isIn(el)) {" +
                            "    if (typeof el.focus === 'function') el.focus();" +
                            "    if (el.isContentEditable) {" +
                            "      el.innerText = val;" +
                            "    } else {" +
                            "      var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;" +
                            "      var descriptor = Object.getOwnPropertyDescriptor(proto, 'value');" +
                            "      if (descriptor && descriptor.set) {" +
                            "        descriptor.set.call(el, val);" +
                            "      } else {" +
                            "        el.value = val;" +
                            "      }" +
                            "    }" +
                            "    el.dispatchEvent(new Event('input', { bubbles: true }));" +
                            "    el.dispatchEvent(new Event('change', { bubbles: true }));" +
                            "    if (!allowSearch) return;" +
                            "    el.dispatchEvent(new KeyboardEvent('keydown', { keyCode: 13, key: 'Enter', bubbles: true }));" +
                            "    el.dispatchEvent(new KeyboardEvent('keyup', { keyCode: 13, key: 'Enter', bubbles: true }));" +
                            "    if (typeof el.blur === 'function') el.blur();" +
                            "  } else if (allowSearch) {" +
                            "    var encoded = encodeURIComponent(val);" +
                            "    window.location.href = '$safeSearchPrefix' + encoded;" +
                            "  }" +
                            "})('$safeText', $allowSearchFallback);",
                        null
                    )
                }
            )
        }
    }
}
