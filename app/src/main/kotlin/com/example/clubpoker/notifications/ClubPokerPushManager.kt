package com.example.clubpoker.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.clubpoker.data.PokerApiClient
import com.example.clubpoker.data.PushTokenRequest
import com.example.clubpoker.data.SessionStore
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

object ClubPokerPushManager {
    const val CHANNEL_CLUB_GAMES = "club_games"
    const val CHANNEL_CLUB_REQUESTS = "club_requests"
    const val CHANNEL_CLUB_UPDATES = "club_updates"
    const val CHANNEL_YOUR_TURN = "ace_kicker_your_turn"
    const val CHANNEL_LIVE_TABLE = "ace_kicker_live_table"

    const val EXTRA_NOTIF_KIND = "notif_kind"
    const val EXTRA_NOTIF_CLUB_ID = "notif_club_id"
    const val EXTRA_NOTIF_TABLE_ID = "notif_table_id"
    const val EXTRA_NOTIF_TOURNAMENT_ID = "notif_tournament_id"
    const val EXTRA_NOTIF_NOTIFICATION_ID = "notif_notification_id"
    const val EXTRA_NOTIF_INTERNAL_NONCE = "notif_internal_nonce"

    private const val PREFS_NAME = "club_poker_push_state"
    private const val KEY_LAST_FCM_TOKEN = "last_fcm_token"
    private const val KEY_INTERNAL_INTENT_NONCE = "internal_intent_nonce"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processIntentNonce: String = UUID.randomUUID().toString()
    @Volatile
    private var cachedInternalIntentNonce: String? = null

    fun internalIntentNonce(): String = processIntentNonce

    /**
     * Returns a persisted per-install 128-bit CSPRNG hex nonce stored in private app preferences
     * so notification PendingIntents remain trusted across process death (SEC-27).
     */
    fun internalIntentNonce(context: Context): String {
        cachedInternalIntentNonce?.takeIf { it.isNotEmpty() }?.let { return it }
        synchronized(this) {
            cachedInternalIntentNonce?.takeIf { it.isNotEmpty() }?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_INTERNAL_INTENT_NONCE, null)?.trim()
            val resolved = if (!existing.isNullOrEmpty()) {
                existing
            } else {
                val generated = generateInternalIntentNonce()
                prefs.edit().putString(KEY_INTERNAL_INTENT_NONCE, generated).apply()
                generated
            }
            cachedInternalIntentNonce = resolved
            return resolved
        }
    }

    internal fun generateInternalIntentNonce(random: SecureRandom = SecureRandom()): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun isTrustedNotificationIntent(context: Context, suppliedNonce: String?): Boolean =
        isTrustedNotificationIntent(suppliedNonce, expectedNonce = internalIntentNonce(context))

    /**
     * Constant-time check verifying that notification-tap intent extras originated
     * from this app's own `PendingIntent` builder rather than an external app (SEC-27).
     */
    fun isTrustedNotificationIntent(
        suppliedNonce: String?,
        expectedNonce: String = processIntentNonce,
    ): Boolean {
        if (suppliedNonce.isNullOrEmpty() || expectedNonce.isEmpty()) return false
        return MessageDigest.isEqual(
            expectedNonce.toByteArray(Charsets.UTF_8),
            suppliedNonce.toByteArray(Charsets.UTF_8),
        )
    }

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_CLUB_GAMES,
                "Club Games",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when a new poker table launches in your clubs"
            },
            NotificationChannel(
                CHANNEL_CLUB_REQUESTS,
                "Club Requests",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Join requests and membership approvals"
            },
            NotificationChannel(
                CHANNEL_CLUB_UPDATES,
                "Club & Table Alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Manager role updates, ledger summaries, and hosting credit warnings"
            },
            NotificationChannel(
                CHANNEL_YOUR_TURN,
                "Your Turn Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "High-priority reminders when it is your turn to act while in the background"
            },
            NotificationChannel(
                CHANNEL_LIVE_TABLE,
                "Live Table Status",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Ongoing Live Update showing pot, stack, and turn timer while seated at a table"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        channels.forEach { mgr.createNotificationChannel(it) }
    }

    fun syncCurrentToken(context: Context, api: PokerApiClient) {
        val appCtx = context.applicationContext
        ensureNotificationChannels(appCtx)
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            // Firebase is not yet configured (e.g. google-services.json absent); skip safely.
            return
        }
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    onTokenRefreshed(appCtx, api, token)
                }
            }
        }
    }

    fun onTokenRefreshed(context: Context, api: PokerApiClient, token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_FCM_TOKEN, clean)
            .apply()

        val session = SessionStore(appCtx).load()
        if (!session.isSignedIn || !session.ageVerified || session.serverUrl.isBlank()) return
        ioScope.launch {
            api.registerPushToken(
                serverUrl = session.serverUrl,
                token = session.accessToken,
                req = PushTokenRequest(platform = "android", token = clean),
            )
        }
    }

    fun unregisterStoredToken(context: Context, api: PokerApiClient, serverUrl: String, accessToken: String) {
        if (serverUrl.isBlank() || accessToken.isBlank()) return
        val stored = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_FCM_TOKEN, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return
        ioScope.launch {
            api.unregisterPushToken(serverUrl, accessToken, stored)
        }
    }

    fun channelIdForKind(kind: String?): String = when (kind) {
        "YOUR_TURN" -> CHANNEL_YOUR_TURN
        "CLUB_TABLE_STARTED",
        "CLUB_GAME_SCHEDULED",
        "CLUB_GAME_REMINDER",
        "TABLE_RESUMED",
        "TABLE_RECOVERED",
        "TOURNAMENT_CREATED",
        "TOURNAMENT_STARTED",
        "TOURNAMENT_STARTING_SOON",
        "TOURNAMENT_RESUMED",
        "TOURNAMENT_FINAL_TABLE",
        "TOURNAMENT_TABLE_MOVED",
        "TOURNAMENT_FINISHED",
        "TOURNAMENT_CANCELLED",
        "TOURNAMENT_ANNOUNCEMENT",
        "TOURNAMENT_ENTRY_REMOVED", -> CHANNEL_CLUB_GAMES
        "CLUB_JOIN_REQUEST",
        "CLUB_JOIN_DECISION",
        "TABLE_BUYIN_REQUEST",
        "TABLE_BUYIN_DECISION",
        "TOURNAMENT_ENTRY_REQUEST",
        "TOURNAMENT_ENTRY_APPROVED",
        "TOURNAMENT_ENTRY_REJECTED", -> CHANNEL_CLUB_REQUESTS
        else -> CHANNEL_CLUB_UPDATES
    }
}
