package com.example.clubpoker.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.clubpoker.MainActivity
import com.example.clubpoker.R
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class LiveTableNotificationCopy(
    val title: String,
    val contentText: String,
    val subText: String,
    val shortCriticalText: String,
)

object TableLiveUpdateHelper {

    private data class Snapshot(
        val isHeroTurn: Boolean,
        val isPaused: Boolean,
        val title: String,
        val contentText: String,
        val subText: String,
        val shortCriticalText: String,
        val deadlineBucket: Long?,
    )

    private val lastSnapshotByTableId = ConcurrentHashMap<Long, Snapshot>()

    fun notificationIdForLiveTable(tableId: Long): Int =
        0x4B00_0000 or (tableId.hashCode() and 0x00FF_FFFF)

    fun formatCompactLiveChips(value: Long): String {
        val absVal = abs(value)
        return when {
            absVal >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            absVal >= 10_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
            else -> value.toString()
        }
    }

    fun buildLiveTableNotificationCopy(
        tableName: String,
        blindsLabel: String,
        isHeroTurn: Boolean,
        isPaused: Boolean,
        toCall: Long,
        potChips: Long,
        heroStack: Long,
        handNumber: Long,
    ): LiveTableNotificationCopy {
        val cleanName = tableName.trim().ifEmpty { "Ace Kicker Table" }
        val safeBlinds = blindsLabel.trim().ifEmpty { "Play Chips" }
        val safePot = formatCompactLiveChips(potChips.coerceAtLeast(0L))
        val safeStack = formatCompactLiveChips(heroStack.coerceAtLeast(0L))
        val safeHand = handNumber.coerceAtLeast(0L)

        val shortCriticalText = when {
            isPaused -> "PAUSED"
            isHeroTurn -> "TURN"
            else -> {
                val withPrefix = "Pot $safePot"
                if (withPrefix.length <= 7) withPrefix else safePot
            }
        }

        val title = if (isHeroTurn && !isPaused) {
            "Your Turn \u2022 $cleanName"
        } else {
            "$cleanName \u2022 $safeBlinds"
        }

        val contentText = when {
            isPaused -> "Table paused \u2022 Stack $safeStack"
            isHeroTurn -> {
                val prompt = if (toCall > 0L) "Call $toCall" else "Check or Bet"
                "$prompt \u2022 Pot $safePot \u2022 Stack $safeStack"
            }
            else -> "Pot $safePot \u2022 Stack $safeStack \u2022 Play Chips"
        }

        val subText = if (safeHand > 0L) "$safeBlinds \u2022 Hand #$safeHand" else safeBlinds

        return LiveTableNotificationCopy(
            title = title,
            contentText = contentText,
            subText = subText,
            shortCriticalText = shortCriticalText,
        )
    }

    fun upsertLiveTableUpdate(
        context: Context,
        tableId: Long,
        tableName: String,
        blindsLabel: String,
        isHeroTurn: Boolean,
        isPaused: Boolean,
        toCall: Long,
        potChips: Long,
        heroStack: Long,
        remainingSeconds: Int,
        handNumber: Long,
    ) {
        if (tableId <= 0L) return
        val appCtx = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ClubPokerPushManager.ensureNotificationChannels(appCtx)

        val copy = buildLiveTableNotificationCopy(
            tableName = tableName,
            blindsLabel = blindsLabel,
            isHeroTurn = isHeroTurn,
            isPaused = isPaused,
            toCall = toCall,
            potChips = potChips,
            heroStack = heroStack,
            handNumber = handNumber,
        )
        val hasCountdown = isHeroTurn && !isPaused && remainingSeconds > 0
        val deadlineMs = if (hasCountdown) System.currentTimeMillis() + remainingSeconds * 1000L else null
        val deadlineBucket = deadlineMs?.let { it / 3_000L }

        val snapshot = Snapshot(
            isHeroTurn = isHeroTurn && !isPaused,
            isPaused = isPaused,
            title = copy.title,
            contentText = copy.contentText,
            subText = copy.subText,
            shortCriticalText = copy.shortCriticalText,
            deadlineBucket = deadlineBucket,
        )
        if (lastSnapshotByTableId[tableId] == snapshot) return
        lastSnapshotByTableId[tableId] = snapshot

        val notifId = notificationIdForLiveTable(tableId)
        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_INTERNAL_NONCE, ClubPokerPushManager.internalIntentNonce())
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_KIND, "YOUR_TURN")
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_TABLE_ID, tableId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appCtx, ClubPokerPushManager.CHANNEL_LIVE_TABLE).apply {
            setSmallIcon(R.drawable.ic_stat_ace_kicker)
            setContentTitle(copy.title)
            setContentText(copy.contentText)
            setSubText(copy.subText)
            setOngoing(true)
            setRequestPromotedOngoing(true)
            setShortCriticalText(copy.shortCriticalText)
            setOnlyAlertOnce(true)
            setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            setCategory(NotificationCompat.CATEGORY_STATUS)
            setPriority(NotificationCompat.PRIORITY_DEFAULT)
            setContentIntent(pendingIntent)
            if (deadlineMs != null) {
                setWhen(deadlineMs)
                setShowWhen(true)
                setUsesChronometer(true)
                setChronometerCountDown(true)
            } else {
                setShowWhen(false)
                setUsesChronometer(false)
            }
        }.build()

        val mgr = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { mgr.notify(notifId, notification) }
    }

    fun cancelLiveTableUpdate(context: Context, tableId: Long) {
        if (tableId <= 0L) return
        lastSnapshotByTableId.remove(tableId)
        val mgr = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { mgr.cancel(notificationIdForLiveTable(tableId)) }
    }
}
