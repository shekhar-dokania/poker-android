package com.example.clubpoker.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.clubpoker.MainActivity
import com.example.clubpoker.R
import com.example.clubpoker.data.PokerApiClient
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ClubPokerFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        ClubPokerPushManager.onTokenRefreshed(applicationContext, PokerApiClient(), token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        ClubPokerPushManager.ensureNotificationChannels(applicationContext)

        val kind = message.data["kind"]
        val notificationId = message.data["notification_id"]?.toLongOrNull()
        val clubId = message.data["club_id"]?.toLongOrNull()
        val tableId = message.data["table_id"]?.toLongOrNull()
        val tournamentId = message.data["tournament_id"]?.toLongOrNull()
        val title = message.notification?.title ?: message.data["title"] ?: "Ace Kicker"
        val body = message.notification?.body ?: message.data["body"] ?: "You have a new update."

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ClubPokerPushManager.EXTRA_NOTIF_INTERNAL_NONCE, ClubPokerPushManager.internalIntentNonce(applicationContext))
            if (!kind.isNullOrBlank()) putExtra(ClubPokerPushManager.EXTRA_NOTIF_KIND, kind)
            if (notificationId != null && notificationId > 0L) {
                putExtra(ClubPokerPushManager.EXTRA_NOTIF_NOTIFICATION_ID, notificationId)
            }
            if (clubId != null) putExtra(ClubPokerPushManager.EXTRA_NOTIF_CLUB_ID, clubId)
            if (tableId != null) putExtra(ClubPokerPushManager.EXTRA_NOTIF_TABLE_ID, tableId)
            if (tournamentId != null) putExtra(ClubPokerPushManager.EXTRA_NOTIF_TOURNAMENT_ID, tournamentId)
        }

        val requestCode = ((kind.hashCode() * 31) xor (clubId?.toInt() ?: 0) xor (tableId?.toInt() ?: 0) xor (tournamentId?.toInt() ?: 0))
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = ClubPokerPushManager.channelIdForKind(kind)
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_ace_kicker)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notifId = (System.currentTimeMillis() and 0x7FFFFFFFL).toInt()
        mgr.notify(notifId, notification)
    }
}
