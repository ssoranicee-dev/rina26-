package com.example.web

import android.webkit.JavascriptInterface
import com.example.data.WebLinkRepository
import com.example.util.UrlValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray

class WebAppBridge(
    private val repository: WebLinkRepository,
    private val scope: CoroutineScope,
    private val onShowNotification: (title: String, body: String, url: String) -> Unit,
    private val onShareText: (title: String, text: String) -> Unit,
    private val isOnlineProvider: () -> Boolean,
    private val onFeedback: (message: String) -> Unit
) {

    @JavascriptInterface
    fun showNotification(title: String?, body: String?, url: String?) {
        val safeTitle = title.orEmpty().take(MAX_TITLE_LENGTH).ifBlank { "إشعار جديد" }
        val safeBody = body.orEmpty().take(MAX_BODY_LENGTH)
        val safeUrl = url?.takeIf { UrlValidator.isSafeHttpsUrl(it) }.orEmpty()
        onShowNotification(safeTitle, safeBody, safeUrl)
    }

    @JavascriptInterface
    fun showNotification(title: String?, body: String?) {
        showNotification(title, body, "")
    }

    @JavascriptInterface
    fun setLocalData(key: String?, value: String?): Boolean {
        val cleanKey = key?.trim()?.take(MAX_KEY_LENGTH).orEmpty()
        if (cleanKey.isEmpty()) return false
        val cleanValue = value.orEmpty().take(MAX_VALUE_LENGTH)
        scope.launch(Dispatchers.IO) {
            repository.putLocalData(cleanKey, cleanValue)
        }
        return true
    }

    @JavascriptInterface
    fun getLocalData(key: String?): String? {
        val cleanKey = key?.trim()?.take(MAX_KEY_LENGTH).orEmpty()
        if (cleanKey.isEmpty()) return null
        return runBlocking(Dispatchers.IO) {
            repository.getLocalData(cleanKey)
        }
    }

    @JavascriptInterface
    fun removeLocalData(key: String?): Boolean {
        val cleanKey = key?.trim()?.take(MAX_KEY_LENGTH).orEmpty()
        if (cleanKey.isEmpty()) return false
        scope.launch(Dispatchers.IO) {
            repository.removeLocalData(cleanKey)
        }
        return true
    }

    @JavascriptInterface
    fun getAllLocalKeys(): String {
        val keys = runBlocking(Dispatchers.IO) {
            repository.getAllLocalKeys()
        }
        return JSONArray(keys).toString()
    }

    @JavascriptInterface
    fun saveBookmark(title: String?, url: String?): Boolean {
        val safeUrl = url?.takeIf { UrlValidator.isSafeHttpsUrl(it) } ?: return false
        val safeTitle = title.orEmpty().take(MAX_TITLE_LENGTH).ifBlank { safeUrl }
        scope.launch(Dispatchers.IO) {
            repository.saveBookmark(safeTitle, safeUrl)
        }
        onFeedback("تم حفظ الرابط في التخزين المحلي")
        return true
    }

    @JavascriptInterface
    fun shareText(title: String?, text: String?) {
        val safeTitle = title.orEmpty().take(MAX_TITLE_LENGTH)
        val safeText = text.orEmpty().take(MAX_VALUE_LENGTH)
        if (safeText.isBlank()) return
        onShareText(safeTitle, safeText)
    }

    @JavascriptInterface
    fun isOnline(): Boolean = isOnlineProvider()

    companion object {
        const val JS_INTERFACE_NAME = "AndroidApp"
        private const val MAX_TITLE_LENGTH = 160
        private const val MAX_BODY_LENGTH = 1000
        private const val MAX_KEY_LENGTH = 128
        private const val MAX_VALUE_LENGTH = 65536

        /**
         * Bridges standard Web Notification API calls to native Android instant notifications
         * when running inside this WebView wrapper.
         */
        val WEB_NOTIFICATION_POLYFILL_JS = """
            (function() {
                if (typeof window.AndroidApp === 'undefined') return;
                if (window.__weblinkBridgeReady) return;
                window.__weblinkBridgeReady = true;

                try {
                    function NativeNotification(title, options) {
                        var opts = options || {};
                        var body = typeof opts.body === 'string' ? opts.body : '';
                        var url = (opts.data && typeof opts.data.url === 'string') ? opts.data.url : window.location.href;
                        window.AndroidApp.showNotification(String(title || ''), body, url);
                        this.title = String(title || '');
                        this.body = body;
                        this.close = function() {};
                    }
                    NativeNotification.permission = 'granted';
                    NativeNotification.requestPermission = function(cb) {
                        if (typeof cb === 'function') cb('granted');
                        return Promise.resolve('granted');
                    };
                    window.Notification = NativeNotification;
                } catch (e) {}

                try {
                    if (navigator.serviceWorker && navigator.serviceWorker.ready) {
                        navigator.serviceWorker.ready.then(function(reg) {
                            if (reg && !reg.__nativePatched) {
                                reg.__nativePatched = true;
                                reg.showNotification = function(title, options) {
                                    var opts = options || {};
                                    var body = typeof opts.body === 'string' ? opts.body : '';
                                    var url = (opts.data && typeof opts.data.url === 'string') ? opts.data.url : window.location.href;
                                    window.AndroidApp.showNotification(String(title || ''), body, url);
                                    return Promise.resolve();
                                };
                            }
                        }).catch(function() {});
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }
}
