package com.example.ui

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.UserSettings
import com.example.ui.theme.StatusOfflineRed
import com.example.ui.theme.StatusOnlineGreen
import com.example.util.UrlValidator
import com.example.web.WebAppBridge

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    viewModel: MainViewModel,
    webState: WebUiState,
    settings: UserSettings,
    isOnline: Boolean,
    isBookmarked: Boolean,
    onShareUrl: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenStorage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestSettings by rememberUpdatedState(settings)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileUploadCallback
        fileUploadCallback = null
        if (callback != null) {
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            callback.onReceiveValue(uris)
        }
    }

    val bridge = remember(viewModel, scope) {
        WebAppBridge(
            repository = viewModel.repository,
            scope = scope,
            onShowNotification = { title, body, url ->
                viewModel.triggerInstantNotification(
                    title = title,
                    body = body,
                    targetUrl = url,
                    source = "web"
                )
            },
            onShareText = { title, text ->
                onShareUrl(title, text)
            },
            isOnlineProvider = { viewModel.isOnline.value },
            onFeedback = { msg -> viewModel.emitFeedback(msg) }
        )
    }

    // Apply live WebView settings whenever preferences or connectivity change
    LaunchedEffect(webViewRef, settings.offlineCacheEnabled, settings.desktopMode, isOnline) {
        webViewRef?.let { webView ->
            webView.settings.cacheMode = when {
                !isOnline && settings.offlineCacheEnabled -> WebSettings.LOAD_CACHE_ELSE_NETWORK
                settings.offlineCacheEnabled -> WebSettings.LOAD_DEFAULT
                else -> WebSettings.LOAD_NO_CACHE
            }
            val defaultUa = WebSettings.getDefaultUserAgent(context)
            webView.settings.userAgentString = if (settings.desktopMode) {
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            } else {
                "$defaultUa WebLinkApp/1.0"
            }
            webView.settings.useWideViewPort = true
            webView.settings.loadWithOverviewMode = true
        }
    }

    // Handle commands from ViewModel (back, forward, reload, load URL, clear cache)
    LaunchedEffect(viewModel) {
        viewModel.webCommands.collect { cmd ->
            val wv = webViewRef ?: return@collect
            when (cmd.type) {
                WebCommand.Type.LOAD_URL -> {
                    if (UrlValidator.isSafeHttpsUrl(cmd.url)) {
                        wv.loadUrl(cmd.url)
                    }
                }
                WebCommand.Type.LOAD_HOME -> {
                    if (UrlValidator.isSafeHttpsUrl(settings.homeUrl)) {
                        wv.loadUrl(settings.homeUrl)
                    }
                }
                WebCommand.Type.RELOAD -> wv.reload()
                WebCommand.Type.GO_BACK -> if (wv.canGoBack()) wv.goBack()
                WebCommand.Type.GO_FORWARD -> if (wv.canGoForward()) wv.goForward()
                WebCommand.Type.CLEAR_CACHE -> wv.clearCache(true)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Collapsible sleek top bar
        AnimatedVisibility(
            visible = !webState.isFullscreen,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Home shortcut
                        IconButton(
                            onClick = { viewModel.openHome() },
                            modifier = Modifier.testTag("web_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = stringResource(R.string.action_home),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Address & page title pill
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOnline) Icons.Filled.Lock else Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = if (isOnline) StatusOnlineGreen else StatusOfflineRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = webState.pageTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = UrlValidator.extractHost(webState.currentUrl)
                                            .ifBlank { stringResource(R.string.app_name) },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                // Live connectivity badge dot
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) StatusOnlineGreen else StatusOfflineRed)
                                )
                            }
                        }

                        // Bookmark toggle
                        IconButton(
                            onClick = { viewModel.toggleBookmarkCurrentPage() },
                            modifier = Modifier.testTag("web_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = stringResource(
                                    if (isBookmarked) R.string.action_bookmark_saved else R.string.action_bookmark
                                ),
                                tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Overflow actions menu
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("web_more_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "خيارات الصفحة"
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_reload)) },
                                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        viewModel.reloadPage()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_back)) },
                                    enabled = webState.canGoBack,
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.goBack()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_forward)) },
                                    enabled = webState.canGoForward,
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.goForward()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_share)) },
                                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onShareUrl(webState.pageTitle, webState.currentUrl)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_open_external)) },
                                    leadingIcon = { Icon(Icons.Filled.OpenInBrowser, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onOpenExternal(webState.currentUrl)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_fullscreen)) },
                                    leadingIcon = { Icon(Icons.Filled.Fullscreen, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        viewModel.toggleFullscreen()
                                    }
                                )
                            }
                        }
                    }

                    // Offline status banner when disconnected
                    AnimatedVisibility(visible = !isOnline) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.status_offline),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    // Loading progress bar
                    if (webState.isLoading && webState.progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { webState.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    } else if (webState.isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    }
                }
            }
        }

        // Main WebView container + error state + fullscreen exit pill
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("embedded_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        val webSettings = this.settings
                        webSettings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            @Suppress("DEPRECATION")
                            databaseEnabled = true
                            javaScriptCanOpenWindowsAutomatically = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            allowFileAccess = false
                            allowContentAccess = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            mediaPlaybackRequiresUserGesture = false
                            cacheMode = if (isOnline) {
                                WebSettings.LOAD_DEFAULT
                            } else {
                                WebSettings.LOAD_CACHE_ELSE_NETWORK
                            }
                        }

                        addJavascriptInterface(bridge, WebAppBridge.JS_INTERFACE_NAME)

                        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                            if (UrlValidator.isSafeHttpsUrl(url)) {
                                runCatching {
                                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                                        setMimeType(mimetype)
                                        addRequestHeader("User-Agent", userAgent)
                                        setTitle(fileName)
                                        setDescription("جاري تنزيل الملف...")
                                        setNotificationVisibility(
                                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                                        )
                                        setDestinationInExternalPublicDir(
                                            Environment.DIRECTORY_DOWNLOADS,
                                            fileName
                                        )
                                    }
                                    val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    dm.enqueue(request)
                                    viewModel.triggerInstantNotification(
                                        title = "بدأ التنزيل",
                                        body = "جاري تنزيل: $fileName",
                                        targetUrl = url,
                                        source = "download"
                                    )
                                }.onFailure {
                                    onOpenExternal(url)
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                val urlString = uri.toString()

                                if (scheme == "https") {
                                    val currentSettings = latestSettings
                                    val sameOrigin = UrlValidator.isSameOrigin(urlString, currentSettings.homeUrl)
                                    if (!sameOrigin && currentSettings.openExternalInBrowser && request.isForMainFrame) {
                                        // Allow normal web app subdomains & auth redirects inside app if on google/run.app
                                        val host = uri.host?.lowercase().orEmpty()
                                        val isTrustedRedirect = host.endsWith(".run.app") ||
                                            host.endsWith(".google.com") ||
                                            host.endsWith(".gstatic.com") ||
                                            host.endsWith(".firebaseapp.com")
                                        if (!isTrustedRedirect) {
                                            onOpenExternal(urlString)
                                            return true
                                        }
                                    }
                                    return false
                                }

                                // Allow mailto/tel safely through external system apps, block unsafe schemes
                                if (scheme == "mailto" || scheme == "tel") {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (!url.isNullOrBlank()) {
                                    viewModel.onWebPageStarted(url)
                                }
                                view?.evaluateJavascript(WebAppBridge.WEB_NOTIFICATION_POLYFILL_JS, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.evaluateJavascript(WebAppBridge.WEB_NOTIFICATION_POLYFILL_JS, null)
                                CookieManager.getInstance().flush()
                                if (view != null && !url.isNullOrBlank()) {
                                    viewModel.onWebPageFinished(
                                        url = url,
                                        title = view.title,
                                        canGoBack = view.canGoBack(),
                                        canGoForward = view.canGoForward()
                                    )
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    val desc = error?.description?.toString().orEmpty()
                                    viewModel.onWebError(desc)
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                super.onProgressChanged(view, newProgress)
                                viewModel.onWebProgressChanged(newProgress)
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                super.onReceivedTitle(view, title)
                                viewModel.onWebTitleReceived(title)
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                fileUploadCallback?.onReceiveValue(null)
                                fileUploadCallback = filePathCallback
                                return runCatching {
                                    val intent = fileChooserParams?.createIntent()
                                        ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                            type = "*/*"
                                            addCategory(Intent.CATEGORY_OPENABLE)
                                        }
                                    fileChooserLauncher.launch(intent)
                                    true
                                }.getOrElse {
                                    fileUploadCallback = null
                                    false
                                }
                            }
                        }

                        val initial = webState.requestedUrl ?: settings.homeUrl
                        if (UrlValidator.isSafeHttpsUrl(initial)) {
                            loadUrl(initial)
                        }
                        webViewRef = this
                    }
                },
                update = { wv ->
                    viewModel.onWebNavigationState(wv.canGoBack(), wv.canGoForward())
                }
            )

            // Fullscreen floating exit control
            if (webState.isFullscreen) {
                Surface(
                    onClick = { viewModel.setFullscreen(false) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .testTag("web_exit_fullscreen_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = stringResource(R.string.action_exit_fullscreen),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_exit_fullscreen),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            // Friendly offline / error overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = webState.hasError,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                OfflineErrorView(
                    errorDetail = webState.errorMessage,
                    isOnline = isOnline,
                    onRetry = { viewModel.reloadPage() },
                    onOpenStorage = onOpenStorage
                )
            }
        }
    }
}

@Composable
private fun OfflineErrorView(
    errorDetail: String,
    isOnline: Boolean,
    onRetry: () -> Unit,
    onOpenStorage: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_offline_state),
                contentDescription = stringResource(R.string.offline_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(210.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
            Spacer(modifier = Modifier.height(24.dp))
            Surface(
                color = if (isOnline) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Filled.Wifi else Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = if (isOnline) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isOnline) "تعذر تحميل الصفحة حالياً" else stringResource(R.string.status_offline),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOnline) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.offline_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.offline_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (errorDetail.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("offline_retry_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
                OutlinedButton(
                    onClick = onOpenStorage,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("offline_open_storage_button")
                ) {
                    Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_open_storage))
                }
            }
        }
    }
}
