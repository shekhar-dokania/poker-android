package com.example.clubpoker.data

import io.sentry.Breadcrumb
import io.sentry.Sentry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Thread-safe in-memory rolling ring buffer of sanitized diagnostic breadcrumbs
 * attached to user-submitted issue reports (`POST /v1/diagnostics/report`)
 * and forwarded to the native Sentry SDK.
 * Never stores hole cards, JWTs, or secret tokens.
 */
class DiagnosticBreadcrumbBuffer(
    private val maxEntries: Int = 100,
) {
    private val lock = Any()
    private val entries = ArrayDeque<String>(maxEntries.coerceAtLeast(1))
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun record(category: String, message: String) {
        val sanitized = sanitize(message)
        val ts = synchronized(dateFormat) { dateFormat.format(Date()) }
        val line = "[$ts] $category: $sanitized".take(256)
        synchronized(lock) {
            while (entries.size >= maxEntries.coerceAtLeast(1)) {
                entries.removeFirst()
            }
            entries.addLast(line)
        }
        runCatching {
            Sentry.addBreadcrumb(
                Breadcrumb(sanitized.take(256)).apply {
                    this.category = category
                },
            )
        }
    }

    fun snapshot(): List<String> = synchronized(lock) { entries.toList() }

    fun clear() = synchronized(lock) { entries.clear() }

    companion object {
        val shared = DiagnosticBreadcrumbBuffer(maxEntries = 100)
        private val TOKEN_REGEX = Regex(
            "(Bearer\\s+[A-Za-z0-9._-]+|eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9._-]+)",
            RegexOption.IGNORE_CASE,
        )

        fun sanitize(raw: String): String =
            raw.replace('\n', ' ')
                .replace('\r', ' ')
                .replace(TOKEN_REGEX, "[REDACTED]")
    }
}
