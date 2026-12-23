package com.example.ui

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.BookmarkEntity
import com.example.data.LocalKvEntity
import com.example.data.LocalNoteEntity
import com.example.data.NotificationEntity
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.data.WebLinkRepository
import com.example.notifications.InstantNotificationManager
import com.example.util.NetworkMonitor
import com.example.util.UrlValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class WebUiState(
    val currentUrl: String = UserSettings.DEFAULT_APP_URL,
    val pageTitle: String = "رابط ويب",
    val progress: Int = 0,
    val isLoading: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val hasError: Boolean = false,
    val errorMessage: String = "",
    val isFullscreen: Boolean = false,
    val loadRequestVersion: Long = 0L,
    val requestedUrl: String? = null
)

data class WebCommand(
    val id: Long = System.nanoTime(),
    val type: Type,
    val url: String = ""
) {
    enum class Type { LOAD_URL, RELOAD, GO_BACK, GO_FORWARD, CLEAR_CACHE, LOAD_HOME }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val preferences = AppPreferences(appContext)
    val repository = WebLinkRepository(database, preferences)
    val notificationManager = InstantNotificationManager(appContext)
    private val networkMonitor = NetworkMonitor(appContext).also { it.start() }

    val settings: StateFlow<UserSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<LocalNoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = repository.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = repository.unreadNotificationsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val kvEntries: StateFlow<List<LocalKvEntity>> = repository.kvEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _webState = MutableStateFlow(WebUiState())
    val webState: StateFlow<WebUiState> = _webState.asStateFlow()

    private val _hasNotificationPermission =
        MutableStateFlow(notificationManager.hasNotificationPermission())
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _webCommands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 8)
    val webCommands: SharedFlow<WebCommand> = _webCommands.asSharedFlow()

    private var initialUrlResolved = false

    init {
        refreshCacheSize()
        viewModelScope.launch {
            val currentSettings = repository.settings.first()
            if (!initialUrlResolved) {
                initialUrlResolved = true
                val startUrl = if (currentSettings.keepLastUrl &&
                    UrlValidator.isSafeHttpsUrl(currentSettings.lastVisitedUrl)
                ) {
                    currentSettings.lastVisitedUrl
                } else {
                    currentSettings.homeUrl
                }
                _webState.update { it.copy(currentUrl = startUrl, requestedUrl = startUrl) }
            }
        }
    }

    override fun onCleared() {
        networkMonitor.stop()
        super.onCleared()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
        if (tab == AppTab.STORAGE) refreshCacheSize()
        if (tab == AppTab.NOTIFICATIONS) refreshNotificationPermission()
    }

    fun refreshNotificationPermission() {
        _hasNotificationPermission.value = notificationManager.hasNotificationPermission()
    }

    fun openUrlInApp(rawUrl: String) {
        val safeUrl = UrlValidator.normalizeHttpsUrl(rawUrl) ?: return
        initialUrlResolved = true
        _selectedTab.value = AppTab.HOME
        _webState.update {
            it.copy(
                currentUrl = safeUrl,
                hasError = false,
                isLoading = true,
                isFullscreen = false,
                requestedUrl = safeUrl,
                loadRequestVersion = it.loadRequestVersion + 1
            )
        }
        _webCommands.tryEmit(WebCommand(type = WebCommand.Type.LOAD_URL, url = safeUrl))
    }

    fun openHome() {
        val home = settings.value.homeUrl
        openUrlInApp(home)
    }

    fun reloadPage() {
        _webState.update { it.copy(hasError = false, isLoading = true) }
        _webCommands.tryEmit(WebCommand(type = WebCommand.Type.RELOAD))
    }

    fun goBack() {
        _webCommands.tryEmit(WebCommand(type = WebCommand.Type.GO_BACK))
    }

    fun goForward() {
        _webCommands.tryEmit(WebCommand(type = WebCommand.Type.GO_FORWARD))
    }

    fun toggleFullscreen() {
        _webState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _webState.update { it.copy(isFullscreen = fullscreen) }
    }

    fun onWebPageStarted(url: String) {
        _webState.update {
            it.copy(
                currentUrl = url,
                isLoading = true,
                hasError = false,
                errorMessage = ""
            )
        }
    }

    fun onWebPageFinished(url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
        val cleanTitle = title?.trim()?.takeIf { it.isNotBlank() && it != "about:blank" }
            ?: UrlValidator.extractHost(url).ifBlank { "رابط ويب" }
        _webState.update {
            it.copy(
                currentUrl = url,
                pageTitle = cleanTitle,
                progress = 100,
                isLoading = false,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        if (UrlValidator.isSafeHttpsUrl(url)) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.setLastVisitedUrl(url)
            }
        }
        refreshCacheSize()
    }

    fun onWebProgressChanged(progress: Int) {
        _webState.update { it.copy(progress = progress, isLoading = progress < 100) }
    }

    fun onWebTitleReceived(title: String?) {
        val clean = title?.trim()?.takeIf { it.isNotBlank() && it != "about:blank" } ?: return
        _webState.update { it.copy(pageTitle = clean) }
    }

    fun onWebNavigationState(canGoBack: Boolean, canGoForward: Boolean) {
        _webState.update { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
    }

    fun onWebError(message: String) {
        _webState.update {
            it.copy(
                isLoading = false,
                hasError = true,
                errorMessage = message
            )
        }
    }

    fun emitFeedback(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun toggleBookmarkCurrentPage() {
        val state = _webState.value
        val url = state.currentUrl
        if (!UrlValidator.isSafeHttpsUrl(url)) return
        val existing = bookmarks.value.any { it.url == url }
        viewModelScope.launch {
            if (existing) {
                repository.deleteBookmarkByUrl(url)
                emitFeedback("تمت إزالة الرابط من المحفوظات")
            } else {
                repository.saveBookmark(state.pageTitle, url)
                emitFeedback("تم حفظ الرابط في التخزين المحلي")
            }
        }
    }

    fun addBookmark(title: String, rawUrl: String): Boolean {
        val safeUrl = UrlValidator.normalizeHttpsUrl(rawUrl) ?: run {
            emitFeedback("يرجى إدخال رابط HTTPS صالح")
            return false
        }
        viewModelScope.launch {
            repository.saveBookmark(title.ifBlank { UrlValidator.extractHost(safeUrl) }, safeUrl)
            emitFeedback("تم حفظ الرابط محلياً")
        }
        return true
    }

    fun toggleBookmarkPin(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.toggleBookmarkPin(bookmark) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmarkById(id)
            emitFeedback("تم حذف الرابط المحفوظ")
        }
    }

    fun saveNote(id: Long = 0, title: String, content: String, relatedUrl: String = "") {
        if (title.isBlank() && content.isBlank()) {
            emitFeedback("اكتب عنواناً أو محتوى للملاحظة")
            return
        }
        viewModelScope.launch {
            repository.saveNote(id, title, content, relatedUrl)
            emitFeedback(if (id == 0L) "تم حفظ الملاحظة محلياً" else "تم تحديث الملاحظة")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
            emitFeedback("تم حذف الملاحظة")
        }
    }

    fun putLocalKv(key: String, value: String) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) {
            emitFeedback("يرجى إدخال مفتاح صالح")
            return
        }
        viewModelScope.launch {
            repository.putLocalData(cleanKey, value)
            emitFeedback("تم حفظ السجل في التخزين المحلي")
        }
    }

    fun deleteLocalKv(key: String) {
        viewModelScope.launch {
            repository.removeLocalData(key)
            emitFeedback("تم حذف السجل المحلي")
        }
    }

    fun triggerInstantNotification(
        title: String,
        body: String,
        targetUrl: String = "",
        source: String = "manual"
    ) {
        val safeUrl = targetUrl.takeIf { UrlValidator.isSafeHttpsUrl(it) }
            ?: settings.value.homeUrl
        viewModelScope.launch {
            val id = repository.recordNotification(
                title = title.ifBlank { "تنبيه فوري" },
                body = body.ifBlank { "لديك إشعار جديد من رابط التطبيق." },
                targetUrl = safeUrl,
                source = source
            )
            if (settings.value.notificationsEnabled) {
                val posted = notificationManager.showInstantNotification(
                    id = id.toInt(),
                    title = title.ifBlank { "تنبيه فوري" },
                    body = body.ifBlank { "لديك إشعار جديد من رابط التطبيق." },
                    targetUrl = safeUrl
                )
                refreshNotificationPermission()
                if (source == "manual") {
                    emitFeedback(
                        if (posted) "تم إرسال الإشعار الفوري وحفظه في السجل"
                        else "تم حفظ الإشعار في السجل (فعّل إذن الإشعارات لعرضه بالشريط)"
                    )
                }
            } else if (source == "manual") {
                emitFeedback("تم الحفظ في السجل (الإشعارات معطّلة من الإعدادات)")
            }
        }
    }

    fun openNotification(notification: NotificationEntity) {
        viewModelScope.launch {
            repository.markNotificationRead(notification.id)
        }
        val url = notification.targetUrl.ifBlank { settings.value.homeUrl }
        if (UrlValidator.isSafeHttpsUrl(url)) {
            openUrlInApp(url)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
            emitFeedback("تم تحديد جميع الإشعارات كمقروءة")
        }
    }

    fun deleteNotification(id: Long) {
        viewModelScope.launch { repository.deleteNotification(id) }
    }

    fun clearAllNotifications() {
        viewModelScope.launch {
            repository.clearNotifications()
            emitFeedback("تم مسح سجل الإشعارات")
        }
    }

    fun updateHomeUrl(rawUrl: String): Boolean {
        val safeUrl = UrlValidator.normalizeHttpsUrl(rawUrl) ?: run {
            emitFeedback("يجب أن يكون الرابط بصيغة https:// صالحة")
            return false
        }
        viewModelScope.launch {
            repository.setHomeUrl(safeUrl)
            emitFeedback("تم تحديث الرابط الأساسي للتطبيق")
            openUrlInApp(safeUrl)
        }
        return true
    }

    fun resetDefaultHomeUrl() {
        viewModelScope.launch {
            val defaultUrl = UserSettings.DEFAULT_APP_URL
            repository.setHomeUrl(defaultUrl)
            emitFeedback("تمت استعادة الرابط الافتراضي")
            openUrlInApp(defaultUrl)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun setOfflineCacheEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setOfflineCacheEnabled(enabled) }
    }

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDesktopMode(enabled)
            _webCommands.tryEmit(WebCommand(type = WebCommand.Type.RELOAD))
        }
    }

    fun setOpenExternalInBrowser(enabled: Boolean) {
        viewModelScope.launch { repository.setOpenExternalInBrowser(enabled) }
    }

    fun setKeepLastUrl(enabled: Boolean) {
        viewModelScope.launch { repository.setKeepLastUrl(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun clearWebCacheOnly() {
        _webCommands.tryEmit(WebCommand(type = WebCommand.Type.CLEAR_CACHE))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.cacheDir.deleteRecursively()
                appContext.cacheDir.mkdirs()
            }
            refreshCacheSize()
            emitFeedback("تم مسح الذاكرة المؤقتة بنجاح")
        }
    }

    fun clearAllWebAndCookies() {
        _webCommands.tryEmit(WebCommand(type = WebCommand.Type.CLEAR_CACHE))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                WebStorage.getInstance().deleteAllData()
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                appContext.cacheDir.deleteRecursively()
                appContext.cacheDir.mkdirs()
            }
            refreshCacheSize()
            emitFeedback("تم مسح بيانات الجلسة والذاكرة المؤقتة")
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val size = calculateDirectorySize(appContext.cacheDir)
            withContext(Dispatchers.Main) {
                _cacheSizeBytes.value = size
            }
        }
    }

    private fun calculateDirectorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { file ->
            total += if (file.isDirectory) calculateDirectorySize(file) else file.length()
        }
        return total
    }
}
