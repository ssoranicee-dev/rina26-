package com.example.util

import android.net.Uri
import android.util.Patterns

object UrlValidator {
    fun isSafeHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val trimmed = rawUrl.trim()
        val parsed = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return false
        }
        val scheme = parsed.scheme?.lowercase() ?: return false
        val host = parsed.host?.lowercase().orEmpty()
        return scheme == "https" && host.isNotBlank() && !host.contains(" ")
    }

    fun normalizeHttpsUrl(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        val candidate = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> return null
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }
        return if (isSafeHttpsUrl(candidate)) candidate else null
    }

    fun extractHost(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        return try {
            Uri.parse(rawUrl).host?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun isSameOrigin(urlA: String?, urlB: String?): Boolean {
        if (urlA.isNullOrBlank() || urlB.isNullOrBlank()) return false
        return extractHost(urlA).equals(extractHost(urlB), ignoreCase = true)
    }

    fun extractFirstHttpsUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val matcher = Patterns.WEB_URL.matcher(sharedText)
        while (matcher.find()) {
            val match = matcher.group()
            val normalized = normalizeHttpsUrl(match)
            if (normalized != null) return normalized
        }
        return null
    }
}
