package com.denser.june.notification.zen

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.denser.june.core.domain.model.ReflectData
import com.denser.june.core.domain.model.ZenMoment
import com.denser.june.core.domain.model.nextDue
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * One alarm for whichever Zen moment comes next; [ZenReceiver] sets the following one when it
 * goes off. Any number of moments a day works the same way.
 */
object ZenScheduler {
    private const val REQUEST_CODE = 1002
    private const val COMPASS_REQUEST_CODE = 1003
    private const val COMPASS_HOUR = 19

    fun schedule(context: Context, moments: List<ZenMoment>) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val next = moments.nextDue(LocalDateTime.now())
        val intent = Intent(context, ZenReceiver::class.java).apply {
            action = ZenReceiver.ACTION_DUE
            putExtra(ZenReceiver.EXTRA_IDS, next?.second.orEmpty().map { it.id }.toTypedArray())
        }
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (next == null) {
            alarms.cancel(pending)
            return
        }
        val at = next.first.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (canBeExact(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    /** The three-monthly compass reminder. A time already past is left to the Reflect screen to point out. */
    fun scheduleCompass(context: Context, data: ReflectData) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context, COMPASS_REQUEST_CODE,
            Intent(context, ZenReceiver::class.java).setAction(ZenReceiver.ACTION_COMPASS_DUE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val due = data.nextCompassDate?.atTime(COMPASS_HOUR, 0)
        if (!data.compassReminder || due == null || !due.isAfter(LocalDateTime.now())) {
            alarms.cancel(pending)
            return
        }
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, due.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pending
        )
    }

    /** Without this permission Android may deliver the notification a while late. */
    fun canBeExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
}
