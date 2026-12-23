package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ThemeMode
import com.example.data.UserSettings

@Composable
fun SettingsScreen(
    settings: UserSettings,
    hasNotificationPermission: Boolean,
    cacheSizeBytes: Long,
    onUpdateHomeUrl: (String) -> Boolean,
    onResetDefaultHomeUrl: () -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOfflineCacheChange: (Boolean) -> Unit,
    onDesktopModeChange: (Boolean) -> Unit,
    onOpenExternalChange: (Boolean) -> Unit,
    onKeepLastUrlChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onClearCacheOnly: () -> Unit,
    onClearAllSessionData: () -> Unit,
    onCopiedFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var urlInput by remember { mutableStateOf(settings.homeUrl) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.homeUrl) {
        urlInput = settings.homeUrl
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "إدارة الرابط المدعوم، الإشعارات الفورية، والتخزين المحلي",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Primary URL section
        item {
            SettingsGroupCard(title = stringResource(R.string.settings_link_section)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("رابط التطبيق الأساسي (HTTPS)") },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(settings.homeUrl))
                                onCopiedFeedback("تم نسخ الرابط إلى الحافظة")
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الرابط")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_home_url_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onUpdateHomeUrl(urlInput) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_save_url_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_save))
                    }
                    OutlinedButton(
                        onClick = onResetDefaultHomeUrl,
                        modifier = Modifier.testTag("settings_reset_url_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("الافتراضي")
                    }
                }
                Text(
                    text = "يدعم التطبيق الفتح المباشر للروابط من نوع https://ais-pre-77ptnutui6ejdezzoocnhn-833594716849.europe-west2.run.app ومشاركة الروابط إليه.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Notifications section
        item {
            SettingsGroupCard(title = stringResource(R.string.settings_notifications_section)) {
                SettingsSwitchRow(
                    icon = Icons.Filled.Notifications,
                    title = "تفعيل الإشعارات الفورية",
                    subtitle = if (hasNotificationPermission) {
                        "إذن النظام مفعّل لاستقبال التنبيهات الفورية"
                    } else {
                        "يتطلب تفعيل إذن الإشعارات من النظام"
                    },
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { enabled ->
                        onNotificationsEnabledChange(enabled)
                        if (enabled && !hasNotificationPermission) {
                            onRequestNotificationPermission()
                        }
                    },
                    testTag = "settings_notifications_switch"
                )
                if (!hasNotificationPermission) {
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_enable_notifications))
                    }
                }
            }
        }

        // Storage & Cache section
        item {
            SettingsGroupCard(title = stringResource(R.string.settings_storage_section)) {
                SettingsSwitchRow(
                    icon = Icons.Filled.Cached,
                    title = "التخزين المؤقت للعمل دون إنترنت",
                    subtitle = "يحفظ ملفات الصفحات محلياً لتسريع التحميل عند ضعف الشبكة",
                    checked = settings.offlineCacheEnabled,
                    onCheckedChange = onOfflineCacheChange,
                    testTag = "settings_cache_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                SettingsSwitchRow(
                    icon = Icons.Filled.History,
                    title = "تذكر آخر صفحة مفتوحة",
                    subtitle = "إعادة فتح آخر رابط تم تصفحه عند تشغيل التطبيق",
                    checked = settings.keepLastUrl,
                    onCheckedChange = onKeepLastUrlChange,
                    testTag = "settings_keep_last_url_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearCacheOnly,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "مسح الكاش (${formatBytes(cacheSizeBytes)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("settings_clear_session_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مسح الجلسة")
                    }
                }
            }
        }

        // Browsing experience & Theme section
        item {
            SettingsGroupCard(title = stringResource(R.string.settings_experience_section)) {
                SettingsSwitchRow(
                    icon = Icons.Filled.DesktopWindows,
                    title = "عرض سطح المكتب",
                    subtitle = "طلب نسخة سطح المكتب من الموقع عند التصفح",
                    checked = settings.desktopMode,
                    onCheckedChange = onDesktopModeChange,
                    testTag = "settings_desktop_mode_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                SettingsSwitchRow(
                    icon = Icons.Filled.OpenInBrowser,
                    title = "فتح الروابط الخارجية بالمتصفح",
                    subtitle = "إبقاء التطبيق مركزاً على الرابط الأساسي والنطاقات الموثوقة",
                    checked = settings.openExternalInBrowser,
                    onCheckedChange = onOpenExternalChange,
                    testTag = "settings_external_links_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "مظهر التطبيق",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                val themeOptions = listOf(
                    ThemeMode.SYSTEM to "تلقائي",
                    ThemeMode.LIGHT to "فاتح",
                    ThemeMode.DARK to "داكن"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    themeOptions.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = themeOptions.size
                            ),
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("مسح بيانات الجلسة والكوكيز") },
            text = {
                Text("سيتم حذف ملفات تعريف الارتباط وتخزين المتصفح المؤقت (localStorage)، ولن تتأثر الروابط والملاحظات المحفوظة في قاعدة التطبيق.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearAllSessionData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("تأكيد المسح")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
