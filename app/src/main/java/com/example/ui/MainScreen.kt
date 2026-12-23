package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.util.UrlValidator

@Composable
fun MainScreen(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val webState by viewModel.webState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val kvEntries by viewModel.kvEntries.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val isCurrentBookmarked = remember(bookmarks, webState.currentUrl) {
        bookmarks.any { it.url == webState.currentUrl }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshNotificationPermission()
        if (granted) {
            viewModel.emitFeedback("تم تفعيل إذن الإشعارات الفورية بنجاح")
        } else {
            viewModel.emitFeedback("يمكنك تفعيل الإشعارات لاحقاً من إعدادات الجهاز")
        }
    }

    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshNotificationPermission()
        }
    }

    val shareUrl: (String, String) -> Unit = { title, text ->
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, "مشاركة عبر"))
        }
    }

    val openExternal: (String) -> Unit = { url ->
        if (UrlValidator.isSafeHttpsUrl(url)) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Handle back button cleanly for fullscreen, secondary tabs, and WebView history
    BackHandler(enabled = selectedTab != AppTab.HOME || webState.canGoBack || webState.isFullscreen) {
        when {
            webState.isFullscreen -> viewModel.setFullscreen(false)
            selectedTab != AppTab.HOME -> viewModel.selectTab(AppTab.HOME)
            webState.canGoBack -> viewModel.goBack()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showNavChrome = !(selectedTab == AppTab.HOME && webState.isFullscreen)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(visible = !useRail && showNavChrome) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        unreadCount = unreadCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && showNavChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        unreadCount = unreadCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    // Keep WebView alive in background when switching tabs to preserve page & JS state
                    WebViewScreen(
                        viewModel = viewModel,
                        webState = webState,
                        settings = settings,
                        isOnline = isOnline,
                        isBookmarked = isCurrentBookmarked,
                        onShareUrl = shareUrl,
                        onOpenExternal = openExternal,
                        onOpenStorage = { viewModel.selectTab(AppTab.STORAGE) },
                        modifier = Modifier.fillMaxSize()
                    )

                    when (selectedTab) {
                        AppTab.HOME -> Unit
                        AppTab.STORAGE -> {
                            StorageScreen(
                                bookmarks = bookmarks,
                                notes = notes,
                                kvEntries = kvEntries,
                                cacheSizeBytes = cacheSizeBytes,
                                currentPageUrl = webState.currentUrl,
                                onOpenUrl = { viewModel.openUrlInApp(it) },
                                onShareUrl = shareUrl,
                                onAddBookmark = { title, url -> viewModel.addBookmark(title, url) },
                                onTogglePin = { viewModel.toggleBookmarkPin(it) },
                                onDeleteBookmark = { viewModel.deleteBookmark(it) },
                                onSaveNote = { id, title, content, url ->
                                    viewModel.saveNote(id, title, content, url)
                                },
                                onDeleteNote = { viewModel.deleteNote(it) },
                                onPutKv = { key, value -> viewModel.putLocalKv(key, value) },
                                onDeleteKv = { viewModel.deleteLocalKv(it) },
                                onClearCache = { viewModel.clearWebCacheOnly() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AppTab.NOTIFICATIONS -> {
                            NotificationsScreen(
                                notifications = notifications,
                                unreadCount = unreadCount,
                                hasPermission = hasNotificationPermission,
                                notificationsEnabled = settings.notificationsEnabled,
                                defaultTargetUrl = settings.homeUrl,
                                onRequestPermission = requestNotificationPermission,
                                onSendInstantNotification = { title, body, url ->
                                    viewModel.triggerInstantNotification(title, body, url, source = "manual")
                                },
                                onOpenNotification = { viewModel.openNotification(it) },
                                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                onDeleteNotification = { viewModel.deleteNotification(it) },
                                onClearAll = { viewModel.clearAllNotifications() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AppTab.SETTINGS -> {
                            SettingsScreen(
                                settings = settings,
                                hasNotificationPermission = hasNotificationPermission,
                                cacheSizeBytes = cacheSizeBytes,
                                onUpdateHomeUrl = { viewModel.updateHomeUrl(it) },
                                onResetDefaultHomeUrl = { viewModel.resetDefaultHomeUrl() },
                                onNotificationsEnabledChange = { viewModel.setNotificationsEnabled(it) },
                                onRequestNotificationPermission = requestNotificationPermission,
                                onOfflineCacheChange = { viewModel.setOfflineCacheEnabled(it) },
                                onDesktopModeChange = { viewModel.setDesktopMode(it) },
                                onOpenExternalChange = { viewModel.setOpenExternalInBrowser(it) },
                                onKeepLastUrlChange = { viewModel.setKeepLastUrl(it) },
                                onThemeModeChange = { viewModel.setThemeMode(it) },
                                onClearCacheOnly = { viewModel.clearWebCacheOnly() },
                                onClearAllSessionData = { viewModel.clearAllWebAndCookies() },
                                onCopiedFeedback = { viewModel.emitFeedback(it) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    unreadCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.NOTIFICATIONS && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ) {
                    Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
