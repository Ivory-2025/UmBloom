package com.umbloom.app.ui.tracking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.umbloom.app.MainActivity

/**
 * Keeps the app running during a trip, so GPS and steps still count while the user is in
 * another app or the screen is off. TrackingViewModel does the counting.
 */
class TrackingService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = NotificationChannel(
            CHANNEL_ID, "Trip tracking", NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Trip in progress"
        val type =
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID,
            notification(this, title, "UMbloom is counting your distance."), type
        )
        return START_NOT_STICKY
    }

    /** The user swiped the app away, so the trip is over. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "trip_tracking"
        private const val NOTIFICATION_ID = 1
        private const val EXTRA_TITLE = "title"

        /** Call this only while the app is on the screen and location is allowed. */
        fun start(context: Context, title: String) {
            val intent = Intent(context, TrackingService::class.java).putExtra(EXTRA_TITLE, title)
            ContextCompat.startForegroundService(context, intent)
        }

        /** Changes the notification after arrival. The result is kept until the user returns. */
        fun showArrived(context: Context, placeName: String) {
            context.getSystemService(NotificationManager::class.java).notify(
                NOTIFICATION_ID,
                notification(context, "You arrived at $placeName", "Tap to save your trip and see your result.")
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TrackingService::class.java))
        }

        private fun notification(context: Context, title: String, text: String): Notification {
            val openApp = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openApp)
                .setOngoing(true)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }
    }
}
