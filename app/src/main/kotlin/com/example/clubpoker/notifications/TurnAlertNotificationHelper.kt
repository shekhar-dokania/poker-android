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

object TurnAlertNotificationHelper {

    fun formatTurnAlertCopy(
        tableName: String,
        toCall: Long,
        remainingSeconds: Int,
    ): Pair<String, String> {
        val cleanName = tableName.trim().ifEmpty { "Table" }
        val secs = remainingSeconds.coerceAtLeast(0)
        val title = "Your Turn \u2022 $cleanName"
        val body = if (toCall > 0L) {
            "Call $toCall \u2022 ${secs}s left"
        } else {
            "Check or Bet \u2022 ${secs}s left"
        }
        return title to body
    }

    fun notificationIdForTable(tableId: Long): Int =
        0x4A00_0000 or (tableId.hashCode() and 0x00FF_FFFF)

    fun showTurnAlert(
        context: Context,
        tableId: Long,
        tableName: String,
        toCall: Long,
        remainingSeconds: Int,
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
        val (title, body) = formatTurnAlertCopy(
            tableName = tableName,
            toCall = toCall,
            remainingSeconds = remainingSeconds,
        )
        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_INTERNAL_NONCE, ClubPokerPushManager.internalIntentNonce(appCtx))
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_KIND, "YOUR_TURN")
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_TABLE_ID, tableId)
        }
        val notifId = notificationIdForTable(tableId)
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(appCtx, ClubPokerPushManager.CHANNEL_YOUR_TURN)
            .setSmallIcon(R.drawable.ic_stat_ace_kicker)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
        val mgr = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { mgr.notify(notifId, notification) }
    }

    fun cancelTurnAlert(context: Context, tableId: Long) {
        if (tableId <= 0L) return
        val mgr = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { mgr.cancel(notificationIdForTable(tableId)) }
    }
}
