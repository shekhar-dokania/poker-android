package com.example.clubpoker.data

import android.content.Context
import android.content.SharedPreferences

enum class BuyInPreference(val key: String) {
    MIN("min"),
    HALF("half"),
    MAX("max"),
    ;

    companion object {
        fun fromKey(raw: String?): BuyInPreference =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: MAX
    }
}

enum class TableVariantOption(
    val wireValue: String,
    val shortLabel: String,
    val displayLabel: String,
) {
    NLH("NLH", "NLH", "Texas Hold'em (NLH)"),
    PLO4("PLO4", "PLO4", "Omaha (PLO4)"),
    PLO5("PLO5", "PLO5", "5-Card Omaha (PLO5)"),
    ROE("ROE", "ROE", "ROE (NLH / PLO4)"),
    ;

    companion object {
        fun fromWire(raw: String?): TableVariantOption = when (raw?.trim()?.uppercase()) {
            "PLO5" -> PLO5
            "PLO4", "PLO" -> PLO4
            "ROE" -> ROE
            else -> NLH
        }
    }
}

data class TableCreationDefaults(
    val variant: TableVariantOption = TableVariantOption.NLH,
    val maxSeats: Int = 6,
    val smallBlind: Long = 10L,
    val bigBlind: Long = 20L,
    val minBuyin: Long = 400L,
    val maxBuyin: Long = 2000L,
    val actionClockMs: Long? = 20_000L,
    val disconnectGraceMs: Long = 60_000L,
    val allowRunItTwice: Boolean = true,
    val allowRabbitHunt: Boolean = true,
    val allowUtgStraddle: Boolean = false,
    val allowMississippiStraddle: Boolean = false,
    val timebankInitialMs: Long = 30_000L,
    val timebankMaxChips: Int = 3,
    val requireBuyinApproval: Boolean = false,
)

enum class TableControlMode(val key: String) {
    REAL_WORLD("real_world"),
    MOBILE_BUTTONS("mobile_buttons"),
    ;

    companion object {
        fun fromKey(raw: String?): TableControlMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: REAL_WORLD
    }
}

data class GameplayDisplayPrefs(
    val fourColorDeck: Boolean = true,
    val displayInBigBlinds: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val hideHoleCardsByDefault: Boolean = false,
    val controlMode: TableControlMode = TableControlMode.REAL_WORLD,
    val radialWheelPosX: Float = 0.04f,
    val radialWheelPosY: Float = 0.08f,
    val chatFabOnLeft: Boolean = false,
    val chatMuted: Boolean = false,
    val hasSeenRealFeltGuide: Boolean = false,
    val showTableHud: Boolean = true,
    val showHandStrength: Boolean = true,
    val tableScreenPrivacy: Boolean = false,
    val showLiveActivityCards: Boolean = true,
)

class UserPreferencesStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.getSharedPreferences("club_poker_user_prefs", Context.MODE_PRIVATE),
    )

    fun loadDisplayPrefs(): GameplayDisplayPrefs = GameplayDisplayPrefs(
        fourColorDeck = prefs.getBoolean(KEY_FOUR_COLOR_DECK, true),
        displayInBigBlinds = prefs.getBoolean(KEY_DISPLAY_IN_BB, false),
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
        soundEffectsEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
        hideHoleCardsByDefault = prefs.getBoolean(KEY_HIDE_HOLE_CARDS, false),
        controlMode = TableControlMode.fromKey(prefs.getString(KEY_TABLE_CONTROL_MODE, TableControlMode.REAL_WORLD.key)),
        radialWheelPosX = prefs.getFloat(KEY_RADIAL_WHEEL_X, 0.04f).coerceIn(0f, 1f),
        radialWheelPosY = prefs.getFloat(KEY_RADIAL_WHEEL_Y, 0.08f).coerceIn(0f, 1f),
        chatFabOnLeft = prefs.getBoolean(KEY_CHAT_FAB_ON_LEFT, false),
        chatMuted = prefs.getBoolean(KEY_CHAT_MUTED, false),
        hasSeenRealFeltGuide = prefs.getBoolean(KEY_HAS_SEEN_REAL_FELT_GUIDE, false),
        showTableHud = prefs.getBoolean(KEY_SHOW_TABLE_HUD, true),
        showHandStrength = prefs.getBoolean(KEY_SHOW_HAND_STRENGTH, true),
        tableScreenPrivacy = prefs.getBoolean(KEY_TABLE_SCREEN_PRIVACY, false),
        showLiveActivityCards = prefs.getBoolean(KEY_SHOW_LIVE_ACTIVITY_CARDS, true),
    )

    fun setFourColorDeck(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOUR_COLOR_DECK, enabled).apply()
    }

    fun setDisplayInBigBlinds(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DISPLAY_IN_BB, enabled).apply()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun setHideHoleCardsByDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_HOLE_CARDS, enabled).apply()
    }

    fun setTableControlMode(mode: TableControlMode) {
        prefs.edit().putString(KEY_TABLE_CONTROL_MODE, mode.key).apply()
    }

    fun setRadialWheelPosition(normX: Float, normY: Float) {
        prefs.edit()
            .putFloat(KEY_RADIAL_WHEEL_X, normX.coerceIn(0f, 1f))
            .putFloat(KEY_RADIAL_WHEEL_Y, normY.coerceIn(0f, 1f))
            .apply()
    }

    fun setChatFabOnLeft(onLeft: Boolean) {
        prefs.edit().putBoolean(KEY_CHAT_FAB_ON_LEFT, onLeft).apply()
    }

    fun setChatMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_CHAT_MUTED, muted).apply()
    }

    fun loadRecentChatEmojis(): List<String> {
        val raw = prefs.getString(KEY_RECENT_CHAT_EMOJIS, "") ?: ""
        return raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun recordRecentChatEmoji(emoji: String, maxCount: Int = 3) {
        val trimmed = emoji.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + loadRecentChatEmojis().filter { it != trimmed })
            .take(maxCount.coerceAtLeast(1))
        prefs.edit().putString(KEY_RECENT_CHAT_EMOJIS, updated.joinToString("|")).apply()
    }

    fun setHasSeenRealFeltGuide(seen: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_SEEN_REAL_FELT_GUIDE, seen).apply()
    }

    fun setShowTableHud(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_TABLE_HUD, enabled).apply()
    }

    fun setShowHandStrength(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_HAND_STRENGTH, enabled).apply()
    }

    fun setTableScreenPrivacy(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TABLE_SCREEN_PRIVACY, enabled).apply()
    }

    fun setShowLiveActivityCards(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_LIVE_ACTIVITY_CARDS, enabled).apply()
    }

    fun markRealFeltGuideSeen() {
        setHasSeenRealFeltGuide(true)
    }

    fun loadBuyInPreference(): BuyInPreference =
        BuyInPreference.fromKey(prefs.getString(KEY_BUYIN_PREF, BuyInPreference.MAX.key))

    fun saveBuyInPreference(pref: BuyInPreference) {
        prefs.edit().putString(KEY_BUYIN_PREF, pref.key).apply()
    }

    fun saveTableLastBuyIn(tableKey: String, amount: Long) {
        val clean = tableKey.trim()
        if (clean.isEmpty() || amount <= 0L) return
        prefs.edit().putLong("last_buyin_$clean", amount).apply()
    }

    fun loadTableLastBuyIn(tableKey: String): Long? {
        val clean = tableKey.trim()
        if (clean.isEmpty()) return null
        val value = prefs.getLong("last_buyin_$clean", 0L)
        return value.takeIf { it > 0L }
    }

    fun computeDefaultBuyIn(minBuyin: Long, maxBuyin: Long): Long {
        val safeMin = minBuyin.coerceAtLeast(1L)
        val safeMax = maxBuyin.coerceAtLeast(safeMin)
        return when (loadBuyInPreference()) {
            BuyInPreference.MIN -> safeMin
            BuyInPreference.HALF -> safeMin + (safeMax - safeMin) / 2L
            BuyInPreference.MAX -> safeMax
        }
    }

    fun loadTableCreationDefaults(): TableCreationDefaults {
        val variantStr = prefs.getString(KEY_TBL_VARIANT, TableVariantOption.NLH.wireValue)
        val variant = TableVariantOption.fromWire(variantStr)
        val clockRaw = prefs.getLong(KEY_TBL_ACTION_CLOCK_MS, 20_000L)
        val actionClockMs = if (clockRaw <= 0L) null else clockRaw
        val timebankInitialMs = prefs.getLong(KEY_TBL_TIMEBANK_INITIAL_MS, 30_000L).coerceIn(0L, 120_000L)
        val defaultChips = if (timebankInitialMs > 0L) 3 else 0
        val storedChips = prefs.getInt(KEY_TBL_TIMEBANK_MAX_CHIPS, defaultChips).coerceIn(0, 10)
        val resolvedChips = if (timebankInitialMs > 0L && storedChips == 0) 3 else storedChips
        return TableCreationDefaults(
            variant = variant,
            maxSeats = prefs.getInt(KEY_TBL_MAX_SEATS, 6).coerceIn(2, 9),
            smallBlind = prefs.getLong(KEY_TBL_SB, 10L).coerceAtLeast(1L),
            bigBlind = prefs.getLong(KEY_TBL_BB, 20L).coerceAtLeast(2L),
            minBuyin = prefs.getLong(KEY_TBL_MIN_BUYIN, 400L).coerceAtLeast(20L),
            maxBuyin = prefs.getLong(KEY_TBL_MAX_BUYIN, 2000L).coerceAtLeast(40L),
            actionClockMs = actionClockMs,
            disconnectGraceMs = prefs.getLong(KEY_TBL_GRACE_MS, 60_000L).coerceIn(15_000L, 180_000L),
            allowRunItTwice = prefs.getBoolean(KEY_TBL_RIT, true),
            allowRabbitHunt = prefs.getBoolean(KEY_TBL_RABBIT, true),
            allowUtgStraddle = prefs.getBoolean(KEY_TBL_UTG_STRADDLE, false),
            allowMississippiStraddle = prefs.getBoolean(KEY_TBL_MISS_STRADDLE, false),
            timebankInitialMs = timebankInitialMs,
            timebankMaxChips = resolvedChips,
            requireBuyinApproval = prefs.getBoolean(KEY_TBL_REQUIRE_BUYIN_APPROVAL, false),
        )
    }

    fun saveTableCreationDefaults(defaults: TableCreationDefaults) {
        val clampedInitialMs = defaults.timebankInitialMs.coerceIn(0L, 120_000L)
        val clampedChips = defaults.timebankMaxChips.coerceIn(0, 10)
        prefs.edit()
            .putString(KEY_TBL_VARIANT, defaults.variant.wireValue)
            .putInt(KEY_TBL_MAX_SEATS, defaults.maxSeats)
            .putLong(KEY_TBL_SB, defaults.smallBlind)
            .putLong(KEY_TBL_BB, defaults.bigBlind)
            .putLong(KEY_TBL_MIN_BUYIN, defaults.minBuyin)
            .putLong(KEY_TBL_MAX_BUYIN, defaults.maxBuyin)
            .putLong(KEY_TBL_ACTION_CLOCK_MS, defaults.actionClockMs ?: 0L)
            .putLong(KEY_TBL_GRACE_MS, defaults.disconnectGraceMs)
            .putBoolean(KEY_TBL_RIT, defaults.allowRunItTwice)
            .putBoolean(KEY_TBL_RABBIT, defaults.allowRabbitHunt)
            .putBoolean(KEY_TBL_UTG_STRADDLE, defaults.allowUtgStraddle)
            .putBoolean(KEY_TBL_MISS_STRADDLE, defaults.allowMississippiStraddle)
            .putLong(KEY_TBL_TIMEBANK_INITIAL_MS, clampedInitialMs)
            .putInt(KEY_TBL_TIMEBANK_MAX_CHIPS, clampedChips)
            .putBoolean(KEY_TBL_REQUIRE_BUYIN_APPROVAL, defaults.requireBuyinApproval)
            .apply()
    }

    fun getClubScheduleTimezone(clubId: Long): String? =
        prefs.getString("$KEY_CLUB_SCHEDULE_TZ_PREFIX$clubId", null)?.takeIf { it.isNotBlank() }

    fun setClubScheduleTimezone(clubId: Long, timezoneId: String) {
        val trimmed = timezoneId.trim()
        if (trimmed.isNotEmpty()) {
            prefs.edit().putString("$KEY_CLUB_SCHEDULE_TZ_PREFIX$clubId", trimmed).apply()
        }
    }

    companion object {
        private const val KEY_FOUR_COLOR_DECK = "four_color_deck"
        private const val KEY_DISPLAY_IN_BB = "display_in_bb"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_SOUND_ENABLED = "sound_effects_enabled"
        private const val KEY_HIDE_HOLE_CARDS = "hide_hole_cards"
        private const val KEY_TABLE_CONTROL_MODE = "table_control_mode"
        private const val KEY_RADIAL_WHEEL_X = "radial_wheel_pos_x"
        private const val KEY_RADIAL_WHEEL_Y = "radial_wheel_pos_y"
        private const val KEY_CHAT_FAB_ON_LEFT = "chat_fab_on_left"
        private const val KEY_CHAT_MUTED = "chat_muted"
        private const val KEY_RECENT_CHAT_EMOJIS = "recent_chat_emojis"
        private const val KEY_HAS_SEEN_REAL_FELT_GUIDE = "has_seen_real_felt_guide"
        private const val KEY_SHOW_TABLE_HUD = "show_table_hud"
        private const val KEY_SHOW_HAND_STRENGTH = "show_hand_strength"
        const val KEY_TABLE_SCREEN_PRIVACY = "club_poker.prefs.table_screen_privacy"
        private const val KEY_SHOW_LIVE_ACTIVITY_CARDS = "club_poker.prefs.show_live_activity_cards"
        private const val KEY_BUYIN_PREF = "buyin_pref"

        private const val KEY_TBL_VARIANT = "tbl_variant"
        private const val KEY_TBL_MAX_SEATS = "tbl_max_seats"
        private const val KEY_TBL_SB = "tbl_sb"
        private const val KEY_TBL_BB = "tbl_bb"
        private const val KEY_TBL_MIN_BUYIN = "tbl_min_buyin"
        private const val KEY_TBL_MAX_BUYIN = "tbl_max_buyin"
        private const val KEY_TBL_ACTION_CLOCK_MS = "tbl_action_clock_ms"
        private const val KEY_TBL_GRACE_MS = "tbl_grace_ms"
        private const val KEY_TBL_RIT = "tbl_rit"
        private const val KEY_TBL_RABBIT = "tbl_rabbit"
        private const val KEY_TBL_UTG_STRADDLE = "tbl_utg_straddle"
        private const val KEY_TBL_MISS_STRADDLE = "tbl_miss_straddle"
        private const val KEY_TBL_TIMEBANK_INITIAL_MS = "tbl_timebank_initial_ms"
        private const val KEY_TBL_TIMEBANK_MAX_CHIPS = "tbl_timebank_max_chips"
        private const val KEY_TBL_REQUIRE_BUYIN_APPROVAL = "tbl_require_buyin_approval"
        private const val KEY_CLUB_SCHEDULE_TZ_PREFIX = "club_schedule_tz_"
    }
}
