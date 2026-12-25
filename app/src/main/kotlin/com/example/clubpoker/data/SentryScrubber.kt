package com.example.clubpoker.data

import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.protocol.Request
import java.util.Locale

/**
 * Pure-Kotlin telemetry sanitizer registered on Sentry's `beforeSend` and
 * `beforeBreadcrumb` hooks to prevent accidental leakage of JWTs, OAuth codes,
 * WS query tokens, cookies, or billing purchase tokens (SEC-23).
 */
object SentryScrubber {
    const val REDACTED = "[REDACTED]"

    private val BEARER_TOKEN_REGEX = Regex(
        pattern = """\b(Bearer)\s+(?!\[REDACTED\])[A-Za-z0-9._~+/=-]+""",
        option = RegexOption.IGNORE_CASE,
    )

    private val JWT_REGEX = Regex(
        pattern = """\beyJ[A-Za-z0-9_-]{4,}\.[A-Za-z0-9_-]{4,}(?:\.[A-Za-z0-9_-]+)?\b""",
    )

    private val SENSITIVE_QUERY_PARAM_REGEX = Regex(
        pattern = """([?&#](?:token|access_token|refresh_token|id_token|jwt|auth|authorization|code|state|client_secret|password|invite_code|api_key|key|secret|sig|signature|phone|phone_number|e164|otp|otp_code|verification_code)=)(?!\[REDACTED\])([^&#\s"']*)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SENSITIVE_KV_REGEX = Regex(
        pattern = """("?(?:token|access_token|refresh_token|id_token|jwt|authorization|proxy-authorization|cookie|set-cookie|password|client_secret|purchase_token|payload_token|fcm_token|push_token|api_key|x-admin-secret|x-promo-admin-secret|phone|phone_number|e164|otp|otp_code|verification_code)"?\s*[:=]\s*"?)(?!Bearer\b)(?!\[REDACTED\])([^"\s,&}\]]+)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val SENSITIVE_HEADER_KEYS = setOf(
        "authorization",
        "proxy-authorization",
        "cookie",
        "set-cookie",
        "x-auth-token",
        "x-api-key",
        "x-admin-secret",
        "x-promo-admin-secret",
        "x-sentry-auth",
    )

    private val SENSITIVE_DATA_KEYS = setOf(
        "token",
        "access_token",
        "refresh_token",
        "id_token",
        "jwt",
        "auth",
        "authorization",
        "proxy-authorization",
        "cookie",
        "set-cookie",
        "cookies",
        "password",
        "client_secret",
        "secret",
        "code",
        "state",
        "purchase_token",
        "payload_token",
        "fcm_token",
        "push_token",
        "invite_code",
        "api_key",
        "x-admin-secret",
        "x-promo-admin-secret",
        "phone",
        "phone_number",
        "e164",
        "otp",
        "otp_code",
        "verification_code",
    )

    fun scrubText(raw: String): String {
        if (raw.isEmpty()) return raw
        val step1 = raw
            .replace(SENSITIVE_QUERY_PARAM_REGEX, "$1$REDACTED")
            .replace(BEARER_TOKEN_REGEX, "$1 $REDACTED")
            .replace(JWT_REGEX, REDACTED)
            .replace(SENSITIVE_KV_REGEX, "$1$REDACTED")
        // Ordering invariant: redact emails BEFORE E.164 phone numbers so subaddressed
        // emails such as `alice+12345678@example.com` are scrubbed cleanly as emails first.
        val step2 = redactEmails(step1)
        return redactE164Phones(step2)
    }

    private fun isEmailLocalChar(ch: Char): Boolean =
        ch in '0'..'9' || ch in 'a'..'z' || ch in 'A'..'Z' ||
            ch == '.' || ch == '_' || ch == '%' || ch == '+' || ch == '-'

    private fun isEmailDomainChar(ch: Char): Boolean =
        ch in '0'..'9' || ch in 'a'..'z' || ch in 'A'..'Z' || ch == '.' || ch == '-'

    private fun redactEmails(input: String): String {
        if ('@' !in input) return input
        val out = StringBuilder(input.length)
        var i = 0
        var lastCopy = 0
        while (i < input.length) {
            if (input[i] == '@') {
                var localStart = i
                while (localStart > lastCopy && isEmailLocalChar(input[localStart - 1])) {
                    localStart--
                }
                var domainEnd = i + 1
                while (domainEnd < input.length && isEmailDomainChar(input[domainEnd])) {
                    domainEnd++
                }
                while (domainEnd > i + 1 && input[domainEnd - 1] == '.') {
                    domainEnd--
                }
                val localLen = i - localStart
                val domain = input.substring(i + 1, domainEnd)
                val dotIdx = domain.lastIndexOf('.')
                val validDomain = if (dotIdx > 0 && dotIdx < domain.length - 1) {
                    val host = domain.substring(0, dotIdx)
                    val tld = domain.substring(dotIdx + 1)
                    host.isNotEmpty() &&
                        !host.startsWith('.') &&
                        !host.endsWith('.') &&
                        tld.length >= 2 &&
                        tld.all { it in 'a'..'z' || it in 'A'..'Z' }
                } else {
                    false
                }
                if (localLen > 0 && validDomain) {
                    out.append(input, lastCopy, localStart)
                    out.append(REDACTED)
                    i = domainEnd
                    lastCopy = domainEnd
                    continue
                }
            }
            i++
        }
        out.append(input, lastCopy, input.length)
        return out.toString()
    }

    private fun isPhonePrefixDisallowed(ch: Char): Boolean =
        ch in '0'..'9' || ch in 'a'..'z' || ch in 'A'..'Z' ||
            ch == '_' || ch == '.' || ch == '+' || ch == '-' || ch == '@'

    private fun isPhoneTrailingDisallowed(ch: Char): Boolean =
        ch in '0'..'9' || ch in 'a'..'z' || ch in 'A'..'Z' || ch == '_' || ch == '@'

    private fun redactE164Phones(input: String): String {
        if ('+' !in input) return input
        val out = StringBuilder(input.length)
        var i = 0
        var lastCopy = 0
        while (i < input.length) {
            if (input[i] == '+' && (i == 0 || !isPhonePrefixDisallowed(input[i - 1]))) {
                var p = i + 1
                var digitCount = 0
                var firstDigit = '\u0000'
                var secondDigit = '\u0000'
                while (p < input.length) {
                    val ch = input[p]
                    if (ch in '0'..'9') {
                        if (digitCount == 0) {
                            firstDigit = ch
                        } else if (digitCount == 1) {
                            secondDigit = ch
                        }
                        digitCount++
                        p++
                    } else if (ch == '-' && p + 1 < input.length && input[p + 1] in '0'..'9') {
                        p++
                    } else {
                        break
                    }
                }
                val validTrailingBoundary = p == input.length || !isPhoneTrailingDisallowed(input[p])
                val validNanpaOrIntl = if (firstDigit == '1') {
                    digitCount == 11 && secondDigit in '2'..'9'
                } else {
                    digitCount in 8..15 && firstDigit in '2'..'9'
                }
                if (validTrailingBoundary && validNanpaOrIntl) {
                    out.append(input, lastCopy, i)
                    out.append(REDACTED)
                    i = p
                    lastCopy = p
                    continue
                }
            }
            i++
        }
        out.append(input, lastCopy, input.length)
        return out.toString()
    }

    fun scrubUrl(raw: String): String = scrubText(raw)

    fun scrubQueryString(raw: String): String {
        if (raw.isEmpty()) return raw
        val normalized = if (raw.startsWith("?")) raw else "?$raw"
        val scrubbed = scrubText(normalized)
        return if (raw.startsWith("?")) scrubbed else scrubbed.removePrefix("?")
    }

    fun scrubHeaders(headers: Map<String, String>): MutableMap<String, String> {
        val out = LinkedHashMap<String, String>(headers.size)
        for ((k, v) in headers) {
            out[k] = if (k.lowercase(Locale.US) in SENSITIVE_HEADER_KEYS) {
                REDACTED
            } else {
                scrubText(v)
            }
        }
        return out
    }

    fun scrubDataMap(data: Map<String, Any?>): MutableMap<String, Any?> {
        val out = LinkedHashMap<String, Any?>(data.size)
        for ((k, v) in data) {
            val lowerKey = k.lowercase(Locale.US)
            out[k] = when {
                lowerKey == "headers" && v is Map<*, *> -> scrubAnyMap(v)
                lowerKey in SENSITIVE_DATA_KEYS || lowerKey in SENSITIVE_HEADER_KEYS -> REDACTED
                v is String -> scrubText(v)
                v is Map<*, *> -> scrubAnyMap(v)
                v is List<*> -> v.map { item ->
                    when (item) {
                        is String -> scrubText(item)
                        is Map<*, *> -> scrubAnyMap(item)
                        else -> item
                    }
                }
                else -> v
            }
        }
        return out
    }

    private fun scrubAnyMap(raw: Map<*, *>): MutableMap<String, Any?> {
        val coerced = LinkedHashMap<String, Any?>(raw.size)
        for ((k, v) in raw) {
            coerced[k?.toString().orEmpty()] = v
        }
        return scrubDataMap(coerced)
    }

    fun scrubRequest(request: Request): Request {
        request.url = request.url?.let(::scrubUrl)
        request.queryString = request.queryString?.let(::scrubQueryString)
        request.headers = request.headers?.let(::scrubHeaders)
        if (request.cookies != null) {
            request.cookies = REDACTED
        }
        val data = request.data
        if (data is String) {
            request.data = scrubText(data)
        } else if (data is Map<*, *>) {
            request.data = scrubAnyMap(data)
        }
        return request
    }

    fun scrubBreadcrumb(breadcrumb: Breadcrumb): Breadcrumb {
        breadcrumb.message = breadcrumb.message?.let(::scrubText)
        val keys = breadcrumb.data.keys.toList()
        for (key in keys) {
            val lowerKey = key.lowercase(Locale.US)
            val value = breadcrumb.data[key]
            when {
                lowerKey == "headers" && value is Map<*, *> -> {
                    breadcrumb.setData(key, scrubAnyMap(value))
                }
                lowerKey in SENSITIVE_DATA_KEYS || lowerKey in SENSITIVE_HEADER_KEYS -> {
                    breadcrumb.setData(key, REDACTED)
                }
                value is String -> {
                    breadcrumb.setData(key, scrubText(value))
                }
                value is Map<*, *> -> {
                    breadcrumb.setData(key, scrubAnyMap(value))
                }
            }
        }
        return breadcrumb
    }

    fun scrubEvent(event: SentryEvent): SentryEvent {
        event.message?.let { msg ->
            msg.formatted = msg.formatted?.let(::scrubText)
            msg.message = msg.message?.let(::scrubText)
        }
        event.request?.let(::scrubRequest)
        event.exceptions?.forEach { ex ->
            ex.value = ex.value?.let(::scrubText)
        }
        event.breadcrumbs?.forEach(::scrubBreadcrumb)
        event.extras?.let { extras ->
            val scrubbed = scrubDataMap(extras)
            for ((k, v) in scrubbed) {
                if (v != null) {
                    event.setExtra(k, v)
                }
            }
        }
        event.user?.let { user ->
            user.ipAddress = null
            user.email = null
            user.username = null
        }
        return event
    }

    fun remoteConfigTags(config: RemoteConfig): Map<String, String> = linkedMapOf(
        "rc_tournaments" to config.tournaments.enabled.toString(),
        "rc_stats" to config.stats.enabled.toString(),
        "rc_opponent_hud" to config.stats.opponentHudEnabled.toString(),
        "rc_quick_seat" to config.quickSeat.enabled.toString(),
        "rc_maintenance" to config.maintenance.enabled.toString(),
    )

    fun tagRemoteConfig(config: RemoteConfig) {
        val tags = remoteConfigTags(config)
        runCatching {
            for ((key, value) in tags) {
                Sentry.setTag(key, value)
            }
        }
    }
}
