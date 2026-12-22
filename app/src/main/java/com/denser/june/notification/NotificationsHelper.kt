package com.denser.june.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.denser.june.MainActivity
import com.denser.june.core.R
import com.denser.june.core.domain.model.ZenMoment

class NotificationsHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.reminders_desc)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showReminderNotification() {
        createNotificationChannel()

        val notificationOptions = listOf(
            context.getString(R.string.reminder_title_1) to context.getString(R.string.reminder_msg_1),
            context.getString(R.string.reminder_title_2) to context.getString(R.string.reminder_msg_2),
            context.getString(R.string.reminder_title_3) to context.getString(R.string.reminder_msg_3),
            context.getString(R.string.reminder_title_4) to context.getString(R.string.reminder_msg_4),
            context.getString(R.string.reminder_title_5) to context.getString(R.string.reminder_msg_5),
            context.getString(R.string.reminder_title_6) to context.getString(R.string.reminder_msg_6),
            context.getString(R.string.reminder_title_7) to context.getString(R.string.reminder_msg_7)
        )

        val (title, message) = notificationOptions.random()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("OPEN_NEW_NOTE", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun showZenNotification(moment: ZenMoment) = showReflectNotification(
        id = ZEN_NOTIFICATION_ID,
        title = "🧘 " + moment.name.ifBlank { context.getString(R.string.zen_title) },
        message = listOf(R.string.zen_message_1, R.string.zen_message_2, R.string.zen_message_3).random(),
        open = Intent(ACTION_ZEN).putExtra(EXTRA_ZEN_ID, moment.id)
    )

    fun showCompassNotification() = showReflectNotification(
        id = COMPASS_NOTIFICATION_ID,
        title = "🧭 " + context.getString(R.string.compass_title),
        message = R.string.compass_message,
        open = Intent(ACTION_COMPASS)
    )

    private fun showReflectNotification(id: Int, title: String, message: Int, open: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    ZEN_CHANNEL_ID,
                    context.getString(R.string.zen_title),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = context.getString(R.string.zen_times_desc) }
            )
        }
        open.setClass(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        notificationManager.notify(
            id,
            NotificationCompat.Builder(context, ZEN_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_notification)
                .setContentTitle(title)
                .setContentText(context.getString(message))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
        )
    }

    companion object {
        const val ACTION_ZEN = "com.denser.june.ACTION_START_ZEN"
        const val ACTION_COMPASS = "com.denser.june.ACTION_OPEN_COMPASS"
        const val EXTRA_ZEN_ID = "com.denser.june.EXTRA_ZEN_ID"
        private const val ZEN_CHANNEL_ID = "zen_channel"
        private const val ZEN_NOTIFICATION_ID = 2
        private const val COMPASS_NOTIFICATION_ID = 3
        private const val CHANNEL_ID = "reminder_channel"
        private const val NOTIFICATION_ID = 1
    }
}