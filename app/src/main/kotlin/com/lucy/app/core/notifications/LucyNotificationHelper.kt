package com.lucy.app.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lucy.app.MainActivity
import com.lucy.app.R

object LucyNotificationHelper {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val dailyChannel = NotificationChannel(
            LucyNotificationPlanner.CHANNEL_DAILY_REMINDER,
            "Daily Check-In Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Reminds you when your daily Lucy check-in reward is ready to claim."
        }

        val goalChannel = NotificationChannel(
            LucyNotificationPlanner.CHANNEL_GOAL_REMINDER,
            "Goal Deadline Nudges",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts you when an active savings goal is due within 3 days or overdue."
        }

        manager.createNotificationChannels(listOf(dailyChannel, goalChannel))
    }

    fun areNotificationsPermitted(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!runtimeGranted) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun postNotifications(
        context: Context,
        notifications: List<PlannedNotification>,
    ) {
        if (notifications.isEmpty() || !areNotificationsPermitted(context)) return
        ensureChannels(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            setPackage(context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val compatManager = NotificationManagerCompat.from(context)
        notifications.forEach { item ->
            val notification = NotificationCompat.Builder(context, item.channelId)
                .setSmallIcon(R.drawable.ic_notification_lucy)
                .setContentTitle(item.title)
                .setContentText(item.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()

            try {
                compatManager.notify(item.id, notification)
            } catch (_: SecurityException) {
                // Permission may be revoked concurrently; fail safely without crashing background worker.
            }
        }
    }
}
