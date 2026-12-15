package com.denser.june.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.content.edit
import com.denser.june.MainActivity
import com.denser.june.R
import com.denser.june.core.domain.repository.JournalRepository
import com.denser.june.presentation.screens.prompts.PromptBank
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate

/**
 * Home-screen widget with a random guided-writing question. A new question each day, or on
 * the shuffle button; tapping the question opens a new entry that answers it.
 */
class PromptWidgetProvider : AppWidgetProvider(), KoinComponent {

    private val journalRepo: JournalRepository by inject()

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context, ids, forceNew = false)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) {
        // Resized: pick the layout that fits the new height.
        refresh(context, intArrayOf(id), forceNew = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SHUFFLE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) refresh(context, intArrayOf(id), forceNew = true)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        prefs(context).edit {
            ids.forEach { remove(keyQuestion(it)); remove(keyTopic(it)); remove(keyDay(it)) }
        }
    }

    private fun refresh(context: Context, ids: IntArray, forceNew: Boolean) {
        val pending = goAsync()
        scope.launch {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val today = LocalDate.now().toString()
                val prefs = prefs(context)
                val answered = runCatching {
                    journalRepo.getAllJournals().mapNotNull { it.prompt?.trim() }.toSet()
                }.getOrDefault(emptySet())
                ids.forEach { id ->
                    var question = prefs.getString(keyQuestion(id), null)
                    var topic = prefs.getString(keyTopic(id), null)
                    val stale = prefs.getString(keyDay(id), null) != today
                    if (forceNew || question == null || stale || question in answered) {
                        val next = PromptBank.random(context, exclude = answered + listOfNotNull(question))
                        if (next != null) {
                            question = next.text
                            topic = "${next.topic.emoji} ${next.topic.name}"
                            prefs.edit {
                                putString(keyQuestion(id), question)
                                putString(keyTopic(id), topic)
                                putString(keyDay(id), today)
                            }
                        }
                    }
                    manager.updateAppWidget(id, views(context, manager, id, question, topic))
                }
            } finally {
                pending.finish()
            }
        }
    }

    /** One row tall: just the question and the shuffle button; taller: the topic above it too. */
    private fun views(context: Context, manager: AppWidgetManager, id: Int, question: String?, topic: String?): RemoteViews {
        val small = layout(context, R.layout.widget_prompt_small, id, question, topic)
        val full = layout(context, R.layout.widget_prompt, id, question, topic)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(mapOf(SizeF(110f, 40f) to small, SizeF(110f, TALL_DP) to full))
        }
        val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        return if (height in 1 until TALL_DP.toInt()) small else full
    }

    private fun layout(context: Context, layoutId: Int, id: Int, question: String?, topic: String?): RemoteViews =
        RemoteViews(context.packageName, layoutId).apply {
            setTextViewText(R.id.widget_prompt_question, question ?: "")
            if (layoutId == R.layout.widget_prompt) setTextViewText(R.id.widget_prompt_topic, topic ?: "💭")

            val write = Intent(context, MainActivity::class.java).apply {
                action = ACTION_WRITE
                putExtra(EXTRA_PROMPT, question)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val writePending = PendingIntent.getActivity(
                context, id, write, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setOnClickPendingIntent(R.id.widget_prompt_root, writePending)

            val shuffle = Intent(context, PromptWidgetProvider::class.java).apply {
                action = ACTION_SHUFFLE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            }
            val shufflePending = PendingIntent.getBroadcast(
                context, id, shuffle, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setOnClickPendingIntent(R.id.widget_prompt_shuffle, shufflePending)
        }

    companion object {
        const val ACTION_WRITE = "com.denser.june.ACTION_WRITE_PROMPT"
        const val EXTRA_PROMPT = "com.denser.june.EXTRA_PROMPT"
        private const val TALL_DP = 100f
        private const val ACTION_SHUFFLE = "com.denser.june.ACTION_SHUFFLE_PROMPT"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun prefs(context: Context) = context.getSharedPreferences("prompt_widget", Context.MODE_PRIVATE)
        private fun keyQuestion(id: Int) = "q_$id"
        private fun keyTopic(id: Int) = "t_$id"
        private fun keyDay(id: Int) = "d_$id"

        /** Re-checks every widget, e.g. after a question was answered. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PromptWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, PromptWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
            )
        }
    }
}
