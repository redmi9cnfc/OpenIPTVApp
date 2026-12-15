package com.kraftplay.openiptv.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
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
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun BrowserScreen(
    initialUrl: String = "https://google.com",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var webView: WebView? by remember { mutableStateOf(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf(tr("Браузер")) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isFullscreenMode by remember { mutableStateOf(false) }

    var showKeyboardDialog by remember { mutableStateOf(false) }
    var keyboardInitialText by remember { mutableStateOf("") }
    var keyboardInputType by remember { mutableStateOf("text") }

    var customView: View? by remember { mutableStateOf(null) }
    var customViewCallback: WebChromeClient.CustomViewCallback? by remember { mutableStateOf(null) }

    DisposableEffect(Unit) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val req = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                ).build()
            audioManager?.requestAudioFocus(req)
            onDispose { audioManager?.abandonAudioFocusRequest(req) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(null, android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.AUDIOFOCUS_GAIN)
            onDispose {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(null)
            }
        }
    }

    BackHandler {
        if (customView != null) {
            customViewCallback?.onCustomViewHidden()
            customView = null
            customViewCallback = null
        } else if (isFullscreenMode) {
            isFullscreenMode = false
        } else if (webView?.canGoBack() == true) {
            webView?.goBack()
        } else {
            com.kraftplay.openiptv.service.SharedPlayerManager.stopPlayback()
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
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                if (!isFullscreenMode) {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(onClick = {
                                    com.kraftplay.openiptv.service.SharedPlayerManager.stopPlayback()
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
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "Browser",
                                    tint = Color(0xFF4285F4),
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = pageTitle.ifEmpty { currentUrl },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    keyboardInitialText = currentUrl
                                    keyboardInputType = "search"
                                    showKeyboardDialog = true
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = tr("Поиск / Ввод адреса"),
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    com.kraftplay.openiptv.util.VoiceInputHelper.startSpeechRecognition(
                                        context = context,
                                        onResult = { query ->
                                            val targetUrl = if (query.startsWith("http://") || query.startsWith("https://")) {
                                                query
                                            } else if (query.contains(".")) {
                                                "https://$query"
                                            } else {
                                                val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
                                                "https://www.google.com/search?q=$encoded"
                                            }
                                            webView?.loadUrl(targetUrl)
                                        }
                                    )
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = tr("Голосовой поиск"),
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
                                IconButton(onClick = {
                                    webView?.loadUrl(initialUrl)
                                }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = tr("Главная страница"),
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
                                IconButton(onClick = { isFullscreenMode = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fullscreen,
                                        contentDescription = tr("На весь экран"),
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    com.kraftplay.openiptv.service.SharedPlayerManager.stopPlayback()
                                    onBack()
                                }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("Выйти"),
                                        tint = Color(0xFFFF5252)
                                    )
                                }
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

                            // Enable Cookies & Third-Party Cookies for OAuth logins
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = true
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.setSupportMultipleWindows(true)
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true

                            // Standard Chrome UA without '; wv' / 'Version/4.0' to allow Google/Yandex OAuth
                            val defaultUa = settings.userAgentString.orEmpty()
                            settings.userAgentString = defaultUa
                                .replace("; wv", "")
                                .replace("Version/4.0 ", "")

                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun getVersion(): String = "1.0.220"

                                    @JavascriptInterface
                                    fun getPlatform(): String = "android"

                                    @JavascriptInterface
                                    fun ready() {}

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
                                        loadUrl("javascript:(function() {" +
                                                "  var el = document.activeElement;" +
                                                "  var isInput = el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable || el.getAttribute('contenteditable') === 'true');" +
                                                "  if (isInput) {" +
                                                "    window.__carLastFocusedInput = el;" +
                                                "    var val = el.value || el.innerText || '';" +
                                                "    var type = (el.getAttribute('type') || 'text').toLowerCase();" +
                                                "    var hint = ((el.name || '') + ' ' + (el.id || '') + ' ' + (el.autocomplete || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();" +
                                                "    if (type !== 'password' && type !== 'search' && /email|e-mail|mail|почт|identifier|login|логин/.test(hint)) type = 'email';" +
                                                "    else if (type !== 'password' && type !== 'email' && /search|поиск|query/.test(hint)) type = 'search';" +
                                                "    if (window.CarBridge) window.CarBridge.onInputFocused(val, type);" +
                                                "  }" +
                                                "})();")
                                    }, 150)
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
                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    injectFocusListener(view)
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val targetUrl = request?.url?.toString().orEmpty()
                                    if (targetUrl.contains("benzac.de/download") || targetUrl.contains("msx.benzac.de/#download") || targetUrl.contains("download_msx")) {
                                        return true
                                    }
                                    return super.shouldOverrideUrlLoading(view, request)
                                }

                                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?) {
                                    handler?.proceed()
                                }

                                override fun onReceivedError(view: WebView?, errorCode: Int, description: String?, failingUrl: String?) {
                                    if (failingUrl?.startsWith("https://", ignoreCase = true) == true) {
                                        val httpFallback = failingUrl.replaceFirst("https://", "http://", ignoreCase = true)
                                        view?.loadUrl(httpFallback)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    currentUrl = url.orEmpty()
                                    pageTitle = view?.title ?: tr("Браузер")
                                    injectFocusListener(view)
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    super.onReceivedTitle(view, title)
                                    if (!title.isNullOrEmpty()) pageTitle = title
                                }

                                override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean {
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
                            loadUrl(initialUrl)
                            webView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isFullscreenMode || customView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .statusBarsPadding(),
                contentAlignment = Alignment.TopStart
            ) {
                Surface(
                    onClick = {
                        if (customView != null) {
                            customViewCallback?.onCustomViewHidden()
                            customView = null
                            customViewCallback = null
                        }
                        isFullscreenMode = false
                    },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = tr("Выйти из полноэкранного режима"),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (showKeyboardDialog) {
            val isPageInputMode = keyboardInputType != "search"
            CarOnScreenKeyboardDialog(
                initialText = keyboardInitialText,
                inputType = keyboardInputType,
                onDismiss = { showKeyboardDialog = false },
                onTextChange = { liveText ->
                    val safeText = liveText.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
                    webView?.evaluateJavascript(
                        "(function(val) {" +
                        "  var isIn = function(n) { return n && (n.tagName === 'INPUT' || n.tagName === 'TEXTAREA' || n.isContentEditable || n.getAttribute('contenteditable') === 'true' || (n.className && String(n.className).indexOf('input') !== -1) || n.getAttribute('role') === 'textbox'); };" +
                        "  var el = isIn(document.activeElement) ? document.activeElement : window.__carLastFocusedInput;" +
                        "  if (isIn(el)) {" +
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
                        "  }" +
                        "})('$safeText');",
                        null
                    )
                },
                onConfirm = { query ->
                    val safeText = query.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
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
                        "    var targetSearchUrl = (val.startsWith('http://') || val.startsWith('https://')) ? val :" +
                        "      (val.indexOf('.') !== -1 && val.indexOf(' ') === -1) ? 'https://' + val :" +
                        "      'https://www.google.com/search?q=' + encodeURIComponent(val);" +
                        "    window.location.href = targetSearchUrl;" +
                        "  }" +
                        "})('$safeText', $allowSearchFallback);",
                        null
                    )
                }
            )
        }
    }
}
