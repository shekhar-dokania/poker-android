package com.example.clubpoker.data

import com.example.clubpoker.ui.billing.HOSTING_CREDITS_DISCLOSURE
import java.util.Locale

data class MaintenanceConfig(
    val enabled: Boolean = false,
    val title: String = "Scheduled Maintenance",
    val message: String = "Ace Kicker is undergoing a brief upgrade. Please check back in a few minutes.",
    val allowActiveTables: Boolean = true,
)

data class PlatformConfig(
    val minSupportedBuild: Int = 1,
    val recommendedBuild: Int = 1,
    val minSupportedVersion: String = "1.0",
    val latestVersion: String = "1.0",
    val forceUpdateTitle: String = "Update Required",
    val forceUpdateMessage: String = "Please update Ace Kicker from Google Play to continue playing.",
    val softUpdateMessage: String = "A newer version of Ace Kicker is available.",
    val storeUrl: String = "https://play.google.com/store/apps/details?id=com.shekhardokania.clubpoker",
)

data class RemoteUrlsConfig(
    val termsUrl: String = "https://acekicker.app/terms",
    val privacyUrl: String = "https://acekicker.app/privacy",
    val dataDeletionUrl: String = "https://acekicker.app/data-deletion",
    val supportUrl: String = "mailto:support@acekicker.app",
    val supportEmail: String = "support@acekicker.app",
    val shareWebBaseUrl: String = "https://acekicker.app",
    val connectivityProbeUrl: String = "https://cp.cloudflare.com/generate_204",
)

data class RemoteAuthConfig(
    val devLoginEnabled: Boolean = false,
    val ageGateCopy: String = "Ace Kicker hosts private play-chip poker games with zero real-world cash value. By continuing, you confirm you are at least 18 years old and agree to our Terms of Service and Privacy Policy, including zero tolerance for objectionable content or abusive behavior.",
    val googleEnabled: Boolean = true,
    val appleEnabled: Boolean = true,
    val facebookEnabled: Boolean = false,
    val facebookOauthDialogUrl: String = "https://www.facebook.com/v21.0/dialog/oauth",
    val phoneEnabled: Boolean = true,
)

data class PlatformBoolToggle(
    val ios: Boolean = false,
    val android: Boolean = false,
)

data class PlatformStringCopy(
    val ios: String = "App Store in-app purchases are temporarily unavailable. Please check your connection and pull to refresh.",
    val android: String = "Google Play Billing is temporarily unavailable on this device. Please ensure you are signed in to Google Play and try refreshing.",
)

data class RemoteBillingRates(
    val hourlyRateCentiCredits: Long = 100L,
    val tickCostCentiCredits: Long = 25L,
    val tickDurationSecs: Long = 900L,
    val starterGrantCentiCredits: Long = 400L,
    val preflightMinCentiCredits: Long = 100L,
)

data class RemoteBillingConfig(
    val iapEnabled: PlatformBoolToggle = PlatformBoolToggle(ios = true, android = true),
    val betaPurchaseEnabled: Boolean = false,
    val promoRedemptionEnabled: PlatformBoolToggle = PlatformBoolToggle(ios = false, android = false),
    val promoHints: List<String> = emptyList(),
    val promoPlaceholder: String = "Enter promo code",
    val promoBannerCopy: String = "Have a promo or voucher code? Redeem it below to add Hosting Credits.",
    val iapUnavailableCopy: PlatformStringCopy = PlatformStringCopy(),
    val iapUnavailableButtonLabel: String = "Unavailable",
    val hostingCreditsDisclosure: String = HOSTING_CREDITS_DISCLOSURE,
    val rates: RemoteBillingRates = RemoteBillingRates(),
    val packs: List<CreditPackItem> = emptyList(),
    val historyPageSize: Int = 30,
)

data class RemoteQuickSeatConfig(
    val enabled: Boolean = true,
    val variants: List<String> = listOf("NLH", "PLO4", "PLO5", "ROE"),
    val defaultVariant: String = "NLH",
    val allowedSeatCounts: List<Int> = listOf(9),
    val defaultMaxSeats: Int = 9,
    val smallBlind: Long = 10L,
    val bigBlind: Long = 20L,
    val minBuyin: Long = 400L,
    val maxBuyin: Long = 4000L,
    val defaultBuyin: Long = 2000L,
    val reloadAmount: Long = 2000L,
    val subtitleCopy: String = "Jump straight into a 10/20 table — no invite needed",
    val lookupMinMs: Long = 4000L,
    val lookupMaxMs: Long = 6800L,
)

data class RemoteTableLimits(
    val minSeats: Int = 2,
    val maxSeats: Int = 9,
    val minBuyinFloor: Long = 20L,
    val maxBuyinCeiling: Long = 2_000_000L,
    val timebankMaxMs: Long = 120_000L,
    val timebankMaxChips: Int = 10,
    val timebankReplenishHands: Int = 10,
    val clubNameMaxLen: Int = 64,
    val tableNameMaxLen: Int = 48,
    val displayNameMaxLen: Int = 32,
)

data class RemoteTablePresets(
    val blinds: List<Pair<Long, Long>> = listOf(10L to 20L, 25L to 50L, 50L to 100L),
    val seatCounts: List<Int> = listOf(2, 6, 9),
    val actionClockSecs: List<Int> = listOf(15, 20, 30, 0),
    val timebankSecs: List<Int> = listOf(0, 15, 30, 60),
    val timebankChips: List<Int> = listOf(1, 2, 3, 5),
    val disconnectGraceSecs: List<Int> = listOf(30, 60),
)

data class RemoteTablesConfig(
    val clubPoolEnabled: Boolean = false,
    val clubPoolMaxBps: Int = 1000,
    val limits: RemoteTableLimits = RemoteTableLimits(),
    val presets: RemoteTablePresets = RemoteTablePresets(),
)

data class RemoteTournamentsConfig(
    val enabled: Boolean = false,
    val maxPlayers: Int = 90,
    val maxTablesPerTournament: Int = 10,
)

data class RemoteStatsConfig(
    val enabled: Boolean = false,
    val opponentHudEnabled: Boolean = true,
    val minHandsForArchetype: Int = 30,
    val minHandsForReliable: Int = 100,
    val proTrialDays: Int = 7,
    val creditPass24hCostCenti: Long = 200L,
    val creditPass7dCostCenti: Long = 500L,
    val creditPass30dCostCenti: Long = 1500L,
    val proMonthlySku: String = "",
    val proAnnualSku: String = "",
)

data class GrievanceCategoryOption(
    val id: String,
    val label: String,
)

data class RemoteWsConfig(
    val heartbeatIntervalMs: Long = 5_000L,
    val staleTimeoutMs: Long = 20_000L,
    val foregroundStaleMs: Long = 12_000L,
    val reconnectMaxBackoffMs: Long = 8_000L,
)

data class RemoteLimitsConfig(
    val handHistoryPageSize: Int = 50,
    val notificationsPageSize: Int = 40,
    val clubTablesPageSize: Int = 150,
    val chatMaxLength: Int = 120,
    val grievanceCategories: List<GrievanceCategoryOption> = listOf(
        GrievanceCategoryOption("Gameplay", "Gameplay"),
        GrievanceCategoryOption("Billing", "Billing"),
        GrievanceCategoryOption("Moderation", "Moderation"),
        GrievanceCategoryOption("Account", "Account"),
        GrievanceCategoryOption("Other", "Other"),
    ),
    val grievanceSubjectMaxLen: Int = 120,
    val grievanceDescriptionMaxLen: Int = 2000,
    val ws: RemoteWsConfig = RemoteWsConfig(),
)

data class RemoteConfig(
    val schemaVersion: Int = 1,
    val configVersion: Long = 1L,
    val ttlSecs: Long = 60L,
    val maintenance: MaintenanceConfig = MaintenanceConfig(),
    val android: PlatformConfig = PlatformConfig(),
    val urls: RemoteUrlsConfig = RemoteUrlsConfig(),
    val auth: RemoteAuthConfig = RemoteAuthConfig(),
    val billing: RemoteBillingConfig = RemoteBillingConfig(),
    val quickSeat: RemoteQuickSeatConfig = RemoteQuickSeatConfig(),
    val tables: RemoteTablesConfig = RemoteTablesConfig(),
    val tournaments: RemoteTournamentsConfig = RemoteTournamentsConfig(),
    val stats: RemoteStatsConfig = RemoteStatsConfig(),
    val limits: RemoteLimitsConfig = RemoteLimitsConfig(),
) {
    companion object {
        val DEFAULT = RemoteConfig()
    }
}

sealed interface AppGateState {
    data object None : AppGateState
    data class SoftUpdate(
        val recommendedBuild: Int,
        val message: String,
        val storeUrl: String,
    ) : AppGateState
    data class ForceUpdate(
        val title: String,
        val message: String,
        val storeUrl: String,
        val supportUrl: String,
    ) : AppGateState
    data class Maintenance(
        val title: String,
        val message: String,
        val supportUrl: String,
    ) : AppGateState
}

fun evaluateAppGate(
    config: RemoteConfig,
    currentBuild: Int,
    isInActiveTable: Boolean,
): AppGateState {
    if (config.maintenance.enabled && !(config.maintenance.allowActiveTables && isInActiveTable)) {
        return AppGateState.Maintenance(
            title = config.maintenance.title,
            message = config.maintenance.message,
            supportUrl = config.urls.supportUrl,
        )
    }
    val platform = config.android
    if (currentBuild < platform.minSupportedBuild) {
        return AppGateState.ForceUpdate(
            title = platform.forceUpdateTitle,
            message = platform.forceUpdateMessage,
            storeUrl = platform.storeUrl,
            supportUrl = config.urls.supportUrl,
        )
    }
    if (currentBuild < platform.recommendedBuild) {
        return AppGateState.SoftUpdate(
            recommendedBuild = platform.recommendedBuild,
            message = platform.softUpdateMessage,
            storeUrl = platform.storeUrl,
        )
    }
    return AppGateState.None
}

private fun sanitizeRemoteUrl(raw: String?, fallback: String): String {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return fallback
    val lower = clean.lowercase(Locale.US)
    return if (lower.startsWith("https://") || lower.startsWith("mailto:")) clean else fallback
}

fun parseRemoteConfig(rawJson: String): RemoteConfig? = runCatching {
    val root = MiniJson.parseObject(rawJson)
    val d = RemoteConfig.DEFAULT

    val maintObj = root.optObjOrNull("maintenance")
    val maintenance = if (maintObj != null) {
        MaintenanceConfig(
            enabled = maintObj.optBool("enabled", d.maintenance.enabled),
            title = maintObj.optString("title", d.maintenance.title).ifBlank { d.maintenance.title },
            message = maintObj.optString("message", d.maintenance.message).ifBlank { d.maintenance.message },
            allowActiveTables = maintObj.optBool("allow_active_tables", d.maintenance.allowActiveTables),
        )
    } else d.maintenance

    val androidObj = root.optObjOrNull("platforms")?.optObjOrNull("android")
    val android = if (androidObj != null) {
        PlatformConfig(
            minSupportedBuild = (androidObj.optIntOrNull("min_supported_build") ?: d.android.minSupportedBuild).coerceAtLeast(1),
            recommendedBuild = (androidObj.optIntOrNull("recommended_build") ?: d.android.recommendedBuild).coerceAtLeast(1),
            minSupportedVersion = androidObj.optString("min_supported_version", d.android.minSupportedVersion).ifBlank { d.android.minSupportedVersion },
            latestVersion = androidObj.optString("latest_version", d.android.latestVersion).ifBlank { d.android.latestVersion },
            forceUpdateTitle = androidObj.optString("force_update_title", d.android.forceUpdateTitle).ifBlank { d.android.forceUpdateTitle },
            forceUpdateMessage = androidObj.optString("force_update_message", d.android.forceUpdateMessage).ifBlank { d.android.forceUpdateMessage },
            softUpdateMessage = androidObj.optString("soft_update_message", d.android.softUpdateMessage).ifBlank { d.android.softUpdateMessage },
            storeUrl = sanitizeRemoteUrl(androidObj.optStringOrNull("store_url"), d.android.storeUrl),
        )
    } else d.android

    val urlsObj = root.optObjOrNull("urls")
    val urls = if (urlsObj != null) {
        RemoteUrlsConfig(
            termsUrl = sanitizeRemoteUrl(urlsObj.optStringOrNull("terms_url"), d.urls.termsUrl),
            privacyUrl = sanitizeRemoteUrl(urlsObj.optStringOrNull("privacy_url"), d.urls.privacyUrl),
            dataDeletionUrl = sanitizeRemoteUrl(urlsObj.optStringOrNull("data_deletion_url"), d.urls.dataDeletionUrl),
            supportUrl = sanitizeRemoteUrl(urlsObj.optStringOrNull("support_url"), d.urls.supportUrl),
            supportEmail = urlsObj.optString("support_email", d.urls.supportEmail).ifBlank { d.urls.supportEmail },
            shareWebBaseUrl = sanitizeRemoteUrl(urlsObj.optStringOrNull("share_web_base_url"), d.urls.shareWebBaseUrl).trimEnd('/'),
            connectivityProbeUrl = sanitizeRemoteUrl(urlsObj.optStringOrNull("connectivity_probe_url"), d.urls.connectivityProbeUrl),
        )
    } else d.urls

    val authObj = root.optObjOrNull("auth")
    val providersObj = authObj?.optObjOrNull("providers")
    val auth = if (authObj != null) {
        RemoteAuthConfig(
            devLoginEnabled = authObj.optBool("dev_login_enabled", d.auth.devLoginEnabled),
            ageGateCopy = authObj.optString("age_gate_copy", d.auth.ageGateCopy).ifBlank { d.auth.ageGateCopy },
            googleEnabled = providersObj?.optObjOrNull("google")?.optBool("enabled", d.auth.googleEnabled) ?: d.auth.googleEnabled,
            appleEnabled = providersObj?.optObjOrNull("apple")?.optBool("enabled", d.auth.appleEnabled) ?: d.auth.appleEnabled,
            facebookEnabled = providersObj?.optObjOrNull("facebook")?.optBool("enabled", d.auth.facebookEnabled) ?: d.auth.facebookEnabled,
            facebookOauthDialogUrl = sanitizeRemoteUrl(
                providersObj?.optObjOrNull("facebook")?.optStringOrNull("oauth_dialog_url"),
                d.auth.facebookOauthDialogUrl,
            ),
            phoneEnabled = providersObj?.optObjOrNull("phone")?.optBool("enabled", d.auth.phoneEnabled) ?: d.auth.phoneEnabled,
        )
    } else d.auth

    val billingObj = root.optObjOrNull("billing")
    val billing = if (billingObj != null) {
        val iapObj = billingObj.optObjOrNull("iap_enabled")
        val promoObj = billingObj.optObjOrNull("promo_redemption_enabled")
        val unavailObj = billingObj.optObjOrNull("iap_unavailable_copy")
        val ratesObj = billingObj.optObjOrNull("rates")
        val packs = billingObj.optObjList("packs").mapNotNull { p ->
            val sku = p.optStringOrNull("sku")?.trim().orEmpty()
            if (sku.isEmpty()) return@mapNotNull null
            CreditPackItem(
                sku = sku,
                title = p.optString("title", sku),
                subtitle = p.optString("subtitle", ""),
                centiCredits = p.optLongOrNull("centi_credits") ?: 0L,
                credits = p.optLongOrNull("credits") ?: 0L,
                estimatedHours = p.optLongOrNull("estimated_hours") ?: 0L,
                displayPrice = p.optString("display_price", "$0.00"),
                currency = p.optString("currency", "USD"),
                badge = p.optStringOrNull("badge")?.takeIf { it.isNotBlank() },
            )
        }
        RemoteBillingConfig(
            iapEnabled = PlatformBoolToggle(
                ios = iapObj?.optBool("ios", d.billing.iapEnabled.ios) ?: d.billing.iapEnabled.ios,
                android = iapObj?.optBool("android", d.billing.iapEnabled.android) ?: d.billing.iapEnabled.android,
            ),
            betaPurchaseEnabled = billingObj.optBool("beta_purchase_enabled", d.billing.betaPurchaseEnabled),
            promoRedemptionEnabled = PlatformBoolToggle(
                ios = promoObj?.optBool("ios", d.billing.promoRedemptionEnabled.ios) ?: d.billing.promoRedemptionEnabled.ios,
                android = promoObj?.optBool("android", d.billing.promoRedemptionEnabled.android) ?: d.billing.promoRedemptionEnabled.android,
            ),
            promoHints = billingObj.optStringList("promo_hints").map { it.trim().uppercase(Locale.US) }.filter { it.isNotEmpty() },
            promoPlaceholder = billingObj.optString("promo_placeholder", d.billing.promoPlaceholder).ifBlank { d.billing.promoPlaceholder },
            promoBannerCopy = billingObj.optString("promo_banner_copy", d.billing.promoBannerCopy).ifBlank { d.billing.promoBannerCopy },
            iapUnavailableCopy = PlatformStringCopy(
                ios = unavailObj?.optString("ios", d.billing.iapUnavailableCopy.ios) ?: d.billing.iapUnavailableCopy.ios,
                android = unavailObj?.optString("android", d.billing.iapUnavailableCopy.android) ?: d.billing.iapUnavailableCopy.android,
            ),
            iapUnavailableButtonLabel = billingObj.optString("iap_unavailable_button_label", d.billing.iapUnavailableButtonLabel).ifBlank { d.billing.iapUnavailableButtonLabel },
            hostingCreditsDisclosure = billingObj.optString("hosting_credits_disclosure", d.billing.hostingCreditsDisclosure).ifBlank { d.billing.hostingCreditsDisclosure },
            rates = if (ratesObj != null) {
                RemoteBillingRates(
                    hourlyRateCentiCredits = (ratesObj.optLongOrNull("hourly_rate_centi_credits") ?: d.billing.rates.hourlyRateCentiCredits).coerceAtLeast(1L),
                    tickCostCentiCredits = (ratesObj.optLongOrNull("tick_cost_centi_credits") ?: d.billing.rates.tickCostCentiCredits).coerceAtLeast(1L),
                    tickDurationSecs = (ratesObj.optLongOrNull("tick_duration_secs") ?: d.billing.rates.tickDurationSecs).coerceAtLeast(60L),
                    starterGrantCentiCredits = (ratesObj.optLongOrNull("starter_grant_centi_credits") ?: d.billing.rates.starterGrantCentiCredits).coerceAtLeast(0L),
                    preflightMinCentiCredits = (ratesObj.optLongOrNull("preflight_min_centi_credits") ?: d.billing.rates.preflightMinCentiCredits).coerceAtLeast(0L),
                )
            } else d.billing.rates,
            packs = packs,
            historyPageSize = (billingObj.optIntOrNull("history_page_size") ?: d.billing.historyPageSize).coerceIn(10, 100),
        )
    } else d.billing

    val qsObj = root.optObjOrNull("quick_seat")
    val quickSeat = if (qsObj != null) {
        val rawMin = (qsObj.optLongOrNull("lookup_min_ms") ?: d.quickSeat.lookupMinMs).coerceIn(0L, 15_000L)
        val rawMax = (qsObj.optLongOrNull("lookup_max_ms") ?: d.quickSeat.lookupMaxMs).coerceIn(rawMin, 15_000L)
        val variants = qsObj.optStringList("variants").map { it.trim().uppercase(Locale.US) }.filter { it.isNotEmpty() }.ifEmpty { d.quickSeat.variants }
        val allowedSeats = qsObj.optIntList("allowed_seat_counts").filter { it in 2..9 }.ifEmpty { d.quickSeat.allowedSeatCounts }
        RemoteQuickSeatConfig(
            enabled = qsObj.optBool("enabled", d.quickSeat.enabled),
            variants = variants,
            defaultVariant = qsObj.optString("default_variant", d.quickSeat.defaultVariant).ifBlank { variants.first() },
            allowedSeatCounts = allowedSeats,
            defaultMaxSeats = (qsObj.optIntOrNull("default_max_seats") ?: allowedSeats.first()).coerceIn(2, 9),
            smallBlind = (qsObj.optLongOrNull("small_blind") ?: d.quickSeat.smallBlind).coerceAtLeast(1L),
            bigBlind = (qsObj.optLongOrNull("big_blind") ?: d.quickSeat.bigBlind).coerceAtLeast(1L),
            minBuyin = (qsObj.optLongOrNull("min_buyin") ?: d.quickSeat.minBuyin).coerceAtLeast(1L),
            maxBuyin = (qsObj.optLongOrNull("max_buyin") ?: d.quickSeat.maxBuyin).coerceAtLeast(1L),
            defaultBuyin = (qsObj.optLongOrNull("default_buyin") ?: d.quickSeat.defaultBuyin).coerceAtLeast(1L),
            reloadAmount = (qsObj.optLongOrNull("reload_amount") ?: d.quickSeat.reloadAmount).coerceAtLeast(1L),
            subtitleCopy = qsObj.optString("subtitle_copy", d.quickSeat.subtitleCopy).ifBlank { d.quickSeat.subtitleCopy },
            lookupMinMs = rawMin,
            lookupMaxMs = rawMax,
        )
    } else d.quickSeat

    val tablesObj = root.optObjOrNull("tables")
    val tLim = tablesObj?.optObjOrNull("limits")
    val tPre = tablesObj?.optObjOrNull("presets")
    val rawBlinds = (tPre?.get("blinds") as? List<*>)?.mapNotNull { entry ->
        val pair = entry as? List<*> ?: return@mapNotNull null
        val sb = (pair.getOrNull(0) as? Number)?.toLong() ?: return@mapNotNull null
        val bb = (pair.getOrNull(1) as? Number)?.toLong() ?: return@mapNotNull null
        if (sb > 0 && bb >= sb) sb to bb else null
    }.orEmpty()
    val tables = RemoteTablesConfig(
        clubPoolEnabled = tablesObj?.optBool("club_pool_enabled", d.tables.clubPoolEnabled) ?: d.tables.clubPoolEnabled,
        clubPoolMaxBps = (tLim?.optIntOrNull("club_pool_max_bps") ?: d.tables.clubPoolMaxBps).coerceIn(0, 1000),
        limits = if (tLim != null) {
            RemoteTableLimits(
                minSeats = (tLim.optIntOrNull("min_seats") ?: d.tables.limits.minSeats).coerceIn(2, 9),
                maxSeats = (tLim.optIntOrNull("max_seats") ?: d.tables.limits.maxSeats).coerceIn(2, 9),
                minBuyinFloor = (tLim.optLongOrNull("min_buyin_floor") ?: d.tables.limits.minBuyinFloor).coerceAtLeast(1L),
                maxBuyinCeiling = (tLim.optLongOrNull("max_buyin_ceiling") ?: d.tables.limits.maxBuyinCeiling).coerceAtLeast(20L),
                timebankMaxMs = (tLim.optLongOrNull("timebank_max_ms") ?: d.tables.limits.timebankMaxMs).coerceIn(0L, 300_000L),
                timebankMaxChips = (tLim.optIntOrNull("timebank_max_chips") ?: d.tables.limits.timebankMaxChips).coerceIn(0, 20),
                timebankReplenishHands = (tLim.optIntOrNull("timebank_replenish_hands") ?: d.tables.limits.timebankReplenishHands).coerceIn(1, 200),
                clubNameMaxLen = (tLim.optIntOrNull("club_name_max_len") ?: d.tables.limits.clubNameMaxLen).coerceIn(16, 128),
                tableNameMaxLen = (tLim.optIntOrNull("table_name_max_len") ?: d.tables.limits.tableNameMaxLen).coerceIn(16, 128),
                displayNameMaxLen = (tLim.optIntOrNull("display_name_max_len") ?: d.tables.limits.displayNameMaxLen).coerceIn(12, 64),
            )
        } else d.tables.limits,
        presets = if (tPre != null) {
            RemoteTablePresets(
                blinds = rawBlinds.ifEmpty { d.tables.presets.blinds },
                seatCounts = tPre.optIntList("seat_counts").filter { it in 2..9 }.ifEmpty { d.tables.presets.seatCounts },
                actionClockSecs = tPre.optIntList("action_clock_secs").filter { it >= 0 }.ifEmpty { d.tables.presets.actionClockSecs },
                timebankSecs = tPre.optIntList("timebank_secs").filter { it >= 0 }.ifEmpty { d.tables.presets.timebankSecs },
                timebankChips = tPre.optIntList("timebank_chips").filter { it >= 0 }.ifEmpty { d.tables.presets.timebankChips },
                disconnectGraceSecs = tPre.optIntList("disconnect_grace_secs").filter { it in 10..120 }.ifEmpty { d.tables.presets.disconnectGraceSecs },
            )
        } else d.tables.presets,
    )

    val limObj = root.optObjOrNull("limits")
    val wsObj = limObj?.optObjOrNull("ws")
    val limits = if (limObj != null) {
        val cats = limObj.optObjList("grievance_categories").mapNotNull { c ->
            val id = c.optStringOrNull("id")?.trim().orEmpty()
            val label = c.optStringOrNull("label")?.trim().orEmpty().ifEmpty { id }
            if (id.isEmpty()) null else GrievanceCategoryOption(id, label)
        }
        RemoteLimitsConfig(
            handHistoryPageSize = (limObj.optIntOrNull("hand_history_page_size") ?: d.limits.handHistoryPageSize).coerceIn(10, 100),
            notificationsPageSize = (limObj.optIntOrNull("notifications_page_size") ?: d.limits.notificationsPageSize).coerceIn(10, 100),
            clubTablesPageSize = (limObj.optIntOrNull("club_tables_page_size") ?: d.limits.clubTablesPageSize).coerceIn(20, 300),
            chatMaxLength = (limObj.optIntOrNull("chat_max_length") ?: d.limits.chatMaxLength).coerceIn(40, 500),
            grievanceCategories = cats.ifEmpty { d.limits.grievanceCategories },
            grievanceSubjectMaxLen = (limObj.optIntOrNull("grievance_subject_max_len") ?: d.limits.grievanceSubjectMaxLen).coerceIn(32, 300),
            grievanceDescriptionMaxLen = (limObj.optIntOrNull("grievance_description_max_len") ?: d.limits.grievanceDescriptionMaxLen).coerceIn(200, 10_000),
            ws = if (wsObj != null) {
                RemoteWsConfig(
                    heartbeatIntervalMs = (wsObj.optLongOrNull("heartbeat_interval_ms") ?: d.limits.ws.heartbeatIntervalMs).coerceIn(2_000L, 30_000L),
                    staleTimeoutMs = (wsObj.optLongOrNull("stale_timeout_ms") ?: d.limits.ws.staleTimeoutMs).coerceIn(8_000L, 60_000L),
                    foregroundStaleMs = (wsObj.optLongOrNull("foreground_stale_ms") ?: d.limits.ws.foregroundStaleMs).coerceIn(5_000L, 60_000L),
                    reconnectMaxBackoffMs = (wsObj.optLongOrNull("reconnect_max_backoff_ms") ?: d.limits.ws.reconnectMaxBackoffMs).coerceIn(2_000L, 30_000L),
                )
            } else d.limits.ws,
        )
    } else d.limits

    val tournObj = root.optObjOrNull("tournaments")
    val tournaments = if (tournObj != null) {
        RemoteTournamentsConfig(
            enabled = tournObj.optBool("enabled", d.tournaments.enabled),
            maxPlayers = (tournObj.optIntOrNull("max_players") ?: d.tournaments.maxPlayers).coerceIn(2, 500),
            maxTablesPerTournament = (tournObj.optIntOrNull("max_tables_per_tournament") ?: d.tournaments.maxTablesPerTournament).coerceIn(1, 100),
        )
    } else d.tournaments

    val statsObj = root.optObjOrNull("stats")
    val stats = if (statsObj != null) {
        val minArchetype = (statsObj.optIntOrNull("min_hands_for_archetype") ?: d.stats.minHandsForArchetype).coerceIn(1, 5000)
        val minReliable = (statsObj.optIntOrNull("min_hands_for_reliable") ?: d.stats.minHandsForReliable).coerceAtLeast(minArchetype)
        RemoteStatsConfig(
            enabled = statsObj.optBool("enabled", d.stats.enabled),
            opponentHudEnabled = statsObj.optBool("opponent_hud_enabled", d.stats.opponentHudEnabled),
            minHandsForArchetype = minArchetype,
            minHandsForReliable = minReliable,
            proTrialDays = (statsObj.optIntOrNull("pro_trial_days") ?: d.stats.proTrialDays).coerceIn(1, 90),
            creditPass24hCostCenti = (statsObj.optLongOrNull("credit_pass_24h_cost_centi") ?: d.stats.creditPass24hCostCenti).coerceAtLeast(0L),
            creditPass7dCostCenti = (statsObj.optLongOrNull("credit_pass_7d_cost_centi") ?: d.stats.creditPass7dCostCenti).coerceAtLeast(0L),
            creditPass30dCostCenti = (statsObj.optLongOrNull("credit_pass_30d_cost_centi") ?: d.stats.creditPass30dCostCenti).coerceAtLeast(0L),
            proMonthlySku = statsObj.optString("pro_monthly_sku", d.stats.proMonthlySku).trim(),
            proAnnualSku = statsObj.optString("pro_annual_sku", d.stats.proAnnualSku).trim(),
        )
    } else d.stats

    RemoteConfig(
        schemaVersion = root.optIntOrNull("schema_version") ?: d.schemaVersion,
        configVersion = root.optLongOrNull("config_version") ?: d.configVersion,
        ttlSecs = (root.optLongOrNull("ttl_secs") ?: d.ttlSecs).coerceIn(15L, 3600L),
        maintenance = maintenance,
        android = android,
        urls = urls,
        auth = auth,
        billing = billing,
        quickSeat = quickSeat,
        tables = tables,
        tournaments = tournaments,
        stats = stats,
        limits = limits,
    )
}.getOrNull()

sealed interface RemoteConfigFetchResult {
    data class Updated(
        val rawJson: String,
        val config: RemoteConfig,
        val etag: String?,
    ) : RemoteConfigFetchResult
    data object NotModified : RemoteConfigFetchResult
    data class Failure(val error: String) : RemoteConfigFetchResult
}
