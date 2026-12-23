package com.example.data

import kotlinx.coroutines.flow.Flow

class WebLinkRepository(
    private val database: AppDatabase,
    private val preferences: AppPreferences
) {
    val bookmarks: Flow<List<BookmarkEntity>> = database.bookmarkDao().getAll()
    val notes: Flow<List<LocalNoteEntity>> = database.localNoteDao().getAll()
    val notifications: Flow<List<NotificationEntity>> = database.notificationDao().getAll()
    val unreadNotificationsCount: Flow<Int> = database.notificationDao().getUnreadCount()
    val kvEntries: Flow<List<LocalKvEntity>> = database.localKvDao().getAll()
    val settings: Flow<UserSettings> = preferences.settingsFlow

    fun isBookmarked(url: String): Flow<Boolean> = database.bookmarkDao().isBookmarked(url)

    suspend fun saveBookmark(title: String, url: String) {
        database.bookmarkDao().insert(
            BookmarkEntity(
                title = title.trim().ifBlank { url },
                url = url.trim()
            )
        )
    }

    suspend fun toggleBookmarkPin(bookmark: BookmarkEntity) {
        database.bookmarkDao().update(bookmark.copy(isPinned = !bookmark.isPinned))
    }

    suspend fun deleteBookmarkById(id: Long) = database.bookmarkDao().deleteById(id)

    suspend fun deleteBookmarkByUrl(url: String) = database.bookmarkDao().deleteByUrl(url)

    suspend fun clearBookmarks() = database.bookmarkDao().clearAll()

    suspend fun saveNote(id: Long = 0, title: String, content: String, relatedUrl: String = "") {
        val entity = LocalNoteEntity(
            id = id,
            title = title.trim().ifBlank { "ملاحظة محلية" },
            content = content.trim(),
            relatedUrl = relatedUrl.trim(),
            updatedAt = System.currentTimeMillis()
        )
        if (id == 0L) {
            database.localNoteDao().insert(entity)
        } else {
            database.localNoteDao().update(entity)
        }
    }

    suspend fun deleteNote(id: Long) = database.localNoteDao().deleteById(id)

    suspend fun clearNotes() = database.localNoteDao().clearAll()

    suspend fun recordNotification(
        title: String,
        body: String,
        targetUrl: String,
        source: String
    ): Long {
        return database.notificationDao().insert(
            NotificationEntity(
                title = title.trim(),
                body = body.trim(),
                targetUrl = targetUrl.trim(),
                source = source,
                isRead = false,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markNotificationRead(id: Long) = database.notificationDao().markRead(id)

    suspend fun markAllNotificationsRead() = database.notificationDao().markAllRead()

    suspend fun deleteNotification(id: Long) = database.notificationDao().deleteById(id)

    suspend fun clearNotifications() = database.notificationDao().clearAll()

    suspend fun putLocalData(key: String, value: String) {
        database.localKvDao().put(
            LocalKvEntity(
                key = key.trim(),
                value = value,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getLocalData(key: String): String? = database.localKvDao().getValue(key.trim())

    suspend fun getAllLocalKeys(): List<String> = database.localKvDao().getAllKeys()

    suspend fun removeLocalData(key: String) = database.localKvDao().deleteByKey(key.trim())

    suspend fun clearLocalData() = database.localKvDao().clearAll()

    suspend fun setHomeUrl(url: String) = preferences.setHomeUrl(url)
    suspend fun setNotificationsEnabled(enabled: Boolean) = preferences.setNotificationsEnabled(enabled)
    suspend fun setOfflineCacheEnabled(enabled: Boolean) = preferences.setOfflineCacheEnabled(enabled)
    suspend fun setDesktopMode(enabled: Boolean) = preferences.setDesktopMode(enabled)
    suspend fun setOpenExternalInBrowser(enabled: Boolean) = preferences.setOpenExternalInBrowser(enabled)
    suspend fun setKeepLastUrl(enabled: Boolean) = preferences.setKeepLastUrl(enabled)
    suspend fun setLastVisitedUrl(url: String) = preferences.setLastVisitedUrl(url)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
}
