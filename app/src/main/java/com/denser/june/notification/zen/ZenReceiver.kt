package com.denser.june.notification.zen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.denser.june.core.data.repository.ReflectRepository
import com.denser.june.notification.NotificationsHelper
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Shows the notification for a due Zen moment or compass check, and keeps the next one scheduled. */
class ZenReceiver : BroadcastReceiver(), KoinComponent {

    private val repository: ReflectRepository by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val moments = repository.data.value.zenMoments
        if (intent.action == ACTION_DUE) {
            val ids = intent.getStringArrayExtra(EXTRA_IDS).orEmpty()
            moments.firstOrNull { it.id in ids && it.enabled }?.let {
                NotificationsHelper(context).showZenNotification(it)
            }
        }
        if (intent.action == ACTION_COMPASS_DUE && repository.data.value.compassReminder) {
            NotificationsHelper(context).showCompassNotification()
        }
        // Also reached after a restart and when the clock or time zone changes.
        ZenScheduler.schedule(context, moments)
        ZenScheduler.scheduleCompass(context, repository.data.value)
    }

    companion object {
        const val ACTION_DUE = "com.denser.june.ACTION_ZEN_DUE"
        const val ACTION_COMPASS_DUE = "com.denser.june.ACTION_COMPASS_DUE"
        const val EXTRA_IDS = "com.denser.june.EXTRA_ZEN_IDS"
    }
}
