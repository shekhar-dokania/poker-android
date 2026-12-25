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
import com.example.clubpoker.proto.PokerCard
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
        val privateCopy: LiveTableNotificationCopy,
        val publicCopy: LiveTableNotificationCopy,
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

    fun formatUnicodeCard(card: PokerCard): String = "${card.rankText}${card.suitSymbol}"

    fun formatCardStrip(cards: List<PokerCard>, maxCount: Int = 5): String =
        cards.take(maxCount).joinToString(" ") { formatUnicodeCard(it) }

    fun buildLiveTableNotificationCopy(
        tableName: String,
        blindsLabel: String,
        isHeroTurn: Boolean,
        isPaused: Boolean,
        toCall: Long,
        potChips: Long,
        heroStack: Long,
        handNumber: Long,
        holeCards: List<String> = emptyList(),
        boardCards: List<String> = emptyList(),
        isDoubleBoard: Boolean = false,
    ): LiveTableNotificationCopy {
        val cleanName = tableName.trim().ifEmpty { "Ace Kicker Table" }
        val safeBlinds = blindsLabel.trim().ifEmpty { "Play Chips" }
        val safePot = formatCompactLiveChips(potChips.coerceAtLeast(0L))
        val safeStack = formatCompactLiveChips(heroStack.coerceAtLeast(0L))
        val safeHand = handNumber.coerceAtLeast(0L)

        // Never place hole cards in shortCriticalText (visible on AOD / locked status bar).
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

        val handSegment = holeCards.take(5).filter { it.isNotBlank() }.joinToString(" ")
        val boardJoin = boardCards.take(5).filter { it.isNotBlank() }.joinToString(" ")
        val boardSegment = if (boardJoin.isNotEmpty()) {
            if (isDoubleBoard) "Board $boardJoin (2x)" else "Board $boardJoin"
        } else {
            ""
        }
        val cardsSegments = listOf(handSegment, boardSegment).filter { it.isNotEmpty() }

        val contentText = when {
            isPaused -> "Table paused \u2022 Stack $safeStack"
            isHeroTurn -> {
                val prompt = if (toCall > 0L) "Call $toCall" else "Check or Bet"
                buildList {
                    add(prompt)
                    addAll(cardsSegments)
                    if (cardsSegments.isEmpty()) {
                        add("Pot $safePot")
                        add("Stack $safeStack")
                    } else {
                        add("Pot $safePot")
                    }
                }.joinToString(" \u2022 ")
            }
            else -> {
                buildList {
                    addAll(cardsSegments)
                    add("Pot $safePot")
                    add("Stack $safeStack")
                    if (cardsSegments.isEmpty()) {
                        add("Play Chips")
                    }
                }.joinToString(" \u2022 ")
            }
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
        holeCards: List<PokerCard> = emptyList(),
        boardCards: List<PokerCard> = emptyList(),
        isDoubleBoard: Boolean = false,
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

        val holeTokens = holeCards.take(5).map { formatUnicodeCard(it) }
        val boardTokens = boardCards.take(5).map { formatUnicodeCard(it) }

        val privateCopy = buildLiveTableNotificationCopy(
            tableName = tableName,
            blindsLabel = blindsLabel,
            isHeroTurn = isHeroTurn,
            isPaused = isPaused,
            toCall = toCall,
            potChips = potChips,
            heroStack = heroStack,
            handNumber = handNumber,
            holeCards = holeTokens,
            boardCards = boardTokens,
            isDoubleBoard = isDoubleBoard,
        )
        // Lock-screen / AOD public version NEVER contains hero's hole cards.
        val publicCopy = buildLiveTableNotificationCopy(
            tableName = tableName,
            blindsLabel = blindsLabel,
            isHeroTurn = isHeroTurn,
            isPaused = isPaused,
            toCall = toCall,
            potChips = potChips,
            heroStack = heroStack,
            handNumber = handNumber,
            holeCards = emptyList(),
            boardCards = boardTokens,
            isDoubleBoard = isDoubleBoard,
        )

        val hasCountdown = isHeroTurn && !isPaused && remainingSeconds > 0
        val deadlineMs = if (hasCountdown) System.currentTimeMillis() + remainingSeconds * 1000L else null
        val deadlineBucket = deadlineMs?.let { it / 3_000L }

        val snapshot = Snapshot(
            isHeroTurn = isHeroTurn && !isPaused,
            isPaused = isPaused,
            privateCopy = privateCopy,
            publicCopy = publicCopy,
            deadlineBucket = deadlineBucket,
        )
        if (lastSnapshotByTableId[tableId] == snapshot) return
        lastSnapshotByTableId[tableId] = snapshot

        val notifId = notificationIdForLiveTable(tableId)
        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_INTERNAL_NONCE, ClubPokerPushManager.internalIntentNonce(appCtx))
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_KIND, "YOUR_TURN")
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_TABLE_ID, tableId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun buildBase(copy: LiveTableNotificationCopy, visibility: Int): NotificationCompat.Builder =
            NotificationCompat.Builder(appCtx, ClubPokerPushManager.CHANNEL_LIVE_TABLE).apply {
                setSmallIcon(R.drawable.ic_stat_ace_kicker)
                setContentTitle(copy.title)
                setContentText(copy.contentText)
                setSubText(copy.subText)
                setOngoing(true)
                setRequestPromotedOngoing(true)
                setShortCriticalText(copy.shortCriticalText)
                setOnlyAlertOnce(true)
                setVisibility(visibility)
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
            }

        val publicNotification = buildBase(publicCopy, NotificationCompat.VISIBILITY_PUBLIC).build()
        val mainNotification = if (holeTokens.isNotEmpty()) {
            buildBase(privateCopy, NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicNotification)
                .build()
        } else {
            publicNotification
        }

        val mgr = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { mgr.notify(notifId, mainNotification) }
    }

    fun cancelLiveTableUpdate(context: Context, tableId: Long) {
        if (tableId <= 0L) return
        lastSnapshotByTableId.remove(tableId)
        val mgr = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { mgr.cancel(notificationIdForLiveTable(tableId)) }
    }
}
