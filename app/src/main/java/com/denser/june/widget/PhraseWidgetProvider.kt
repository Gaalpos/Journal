package com.denser.june.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.edit
import com.denser.june.MainActivity
import com.denser.june.R
import com.denser.june.core.data.repository.ReflectRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDateTime

/**
 * Home-screen widget with one of the user's phrases to remember. It moves on to another a few
 * times a day, or on the shuffle button; tapping it opens the list of phrases.
 */
class PhraseWidgetProvider : AppWidgetProvider(), KoinComponent {

    private val repository: ReflectRepository by inject()

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        ids.forEach { refresh(context, manager, it, forceNew = false) }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SHUFFLE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) refresh(context, AppWidgetManager.getInstance(context), id, forceNew = true)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDeleted(context: Context, ids: IntArray) =
        prefs(context).edit { ids.forEach { remove("p_$it"); remove("s_$it") } }

    private fun refresh(context: Context, manager: AppWidgetManager, id: Int, forceNew: Boolean) {
        val phrases = repository.data.value.phrases
        val prefs = prefs(context)
        val now = LocalDateTime.now()
        val slot = "${now.toLocalDate()}_${now.hour / HOURS_PER_PHRASE}"
        var phrase = phrases.firstOrNull { it.id == prefs.getString("p_$id", null) }
        if (forceNew || phrase == null || prefs.getString("s_$id", null) != slot) {
            phrase = phrases.filter { it != phrase }.randomOrNull() ?: phrase
            prefs.edit {
                putString("p_$id", phrase?.id)
                putString("s_$id", slot)
            }
        }

        val open = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val shuffle = Intent(context, PhraseWidgetProvider::class.java).apply {
            action = ACTION_SHUFFLE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        manager.updateAppWidget(id, RemoteViews(context.packageName, R.layout.widget_phrase).apply {
            setTextViewText(R.id.widget_phrase_text, phrase?.text ?: context.getString(com.denser.june.core.R.string.phrases_widget_empty))
            setOnClickPendingIntent(R.id.widget_phrase_root, PendingIntent.getActivity(context, id, open, flags))
            setOnClickPendingIntent(R.id.widget_phrase_shuffle, PendingIntent.getBroadcast(context, id, shuffle, flags))
        })
    }

    companion object {
        const val ACTION_OPEN = "com.denser.june.ACTION_OPEN_PHRASES"
        private const val ACTION_SHUFFLE = "com.denser.june.ACTION_SHUFFLE_PHRASE"
        private const val HOURS_PER_PHRASE = 6

        private fun prefs(context: Context) = context.getSharedPreferences("phrase_widget", Context.MODE_PRIVATE)

        /** After the phrases change. */
        fun updateAll(context: Context) {
            val ids = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, PhraseWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, PhraseWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
            )
        }
    }
}
