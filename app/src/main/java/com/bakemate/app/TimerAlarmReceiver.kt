package com.bakemate.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        createChannel(context)
        val id = intent.getStringExtra(EXTRA_ID) ?: "unknown"
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Timer $id finished, but notification permission is not granted.")
            return
        }
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) {
            Log.w(TAG, "Timer $id finished, but app notifications are disabled.")
            return
        }
        if (Build.VERSION.SDK_INT >= 26 &&
            context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) {
            Log.w(TAG, "Timer $id finished, but the timer notification channel is disabled.")
            return
        }
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "BakeMate timer"
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(context, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(com.bakemate.app.R.drawable.ic_bakemate)
            .setContentTitle("$label is done")
            .setContentText("Your BakeMate timer has finished.")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            notifications.notify(notificationId(intent), notification)
        } catch (exception: SecurityException) {
            Log.e(TAG, "Could not post notification for timer $id.", exception)
        }
    }

    companion object {
        const val CHANNEL_ID = "bakemate_timers"
        private const val TAG = "TimerAlarmReceiver"
        private const val EXTRA_ID = "timer_id"
        private const val EXTRA_LABEL = "timer_label"

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                val manager = context.getSystemService(NotificationManager::class.java)
                manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Bake timers",
                    NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alerts when a BakeMate timer finishes"
                })
            }
        }

        fun schedule(context: Context, id: String, label: String, atEpochMs: Long) {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            val pending = pendingIntent(context, id, label)
            if (Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atEpochMs, pending)
            } else {
                Log.w(TAG, "Exact alarm access is unavailable; timer $id may be delayed.")
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atEpochMs, pending)
            }
        }

        fun cancel(context: Context, id: String) {
            val pending = pendingIntent(context, id, "")
            context.getSystemService(AlarmManager::class.java).cancel(pending)
            pending.cancel()
        }

        private fun pendingIntent(context: Context, id: String, label: String): PendingIntent {
            val intent = Intent(context, TimerAlarmReceiver::class.java).apply {
                data = Uri.parse("bakemate://timer/$id")
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_LABEL, label)
            }
            return PendingIntent.getBroadcast(context, id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun notificationId(intent: Intent) =
            intent.getStringExtra(EXTRA_ID)?.hashCode() ?: intent.hashCode()
    }
}
