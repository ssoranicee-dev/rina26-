package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ThemeMode
import com.example.notifications.InstantNotificationManager
import com.example.ui.AppTab
import com.example.ui.MainScreen
import com.example.ui.MainViewModel
import com.example.ui.theme.WebLinkTheme
import com.example.util.UrlValidator

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            WebLinkTheme(darkTheme = darkTheme) {
                MainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNotificationPermission()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // 1. Opened from an instant notification tap
        val notificationUrl = intent.getStringExtra(InstantNotificationManager.EXTRA_TARGET_URL)
        if (!notificationUrl.isNullOrBlank() && UrlValidator.isSafeHttpsUrl(notificationUrl)) {
            viewModel.openUrlInApp(notificationUrl)
            intent.removeExtra(InstantNotificationManager.EXTRA_TARGET_URL)
            return
        }
        if (intent.getBooleanExtra(InstantNotificationManager.EXTRA_OPEN_NOTIFICATIONS, false)) {
            viewModel.selectTab(AppTab.NOTIFICATIONS)
            intent.removeExtra(InstantNotificationManager.EXTRA_OPEN_NOTIFICATIONS)
            return
        }

        // 2. Opened via Deep Link / App Link (ACTION_VIEW)
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data?.toString()
            if (UrlValidator.isSafeHttpsUrl(uri)) {
                viewModel.openUrlInApp(uri!!)
                return
            }
        }

        // 3. Opened via Android Share Sheet (ACTION_SEND)
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val extractedUrl = UrlValidator.extractFirstHttpsUrl(sharedText)
            if (extractedUrl != null) {
                viewModel.openUrlInApp(extractedUrl)
                viewModel.emitFeedback("تم فتح الرابط المشارك داخل التطبيق")
            }
        }
    }
}
