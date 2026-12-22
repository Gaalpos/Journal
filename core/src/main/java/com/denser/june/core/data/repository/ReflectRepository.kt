package com.denser.june.core.data.repository

import com.denser.june.core.domain.logging.AppLogger
import com.denser.june.core.domain.model.CompassCheck
import com.denser.june.core.domain.model.Habit
import com.denser.june.core.domain.model.Intention
import com.denser.june.core.domain.model.Phrase
import com.denser.june.core.domain.model.ReflectData
import com.denser.june.core.domain.model.ZenMoment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Habits, phrases to remember, Zen moment times, intentions and the life compass, kept in a small JSON file. */
class ReflectRepository(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _data = MutableStateFlow(read())
    val data: StateFlow<ReflectData> = _data.asStateFlow()

    /** Adds or, if its id is known, replaces. */
    fun saveHabit(habit: Habit) = update { d ->
        d.copy(habits = d.habits.put(habit.copy(updatedAt = System.currentTimeMillis())) { it.id })
    }

    fun deleteHabit(id: String) = update { d -> d.copy(habits = d.habits.filterNot { it.id == id }) }

    fun toggleHabit(id: String, date: LocalDate) = update { d ->
        val day = date.toString()
        d.copy(habits = d.habits.map { h ->
            if (h.id != id) h else h.copy(doneOn = if (day in h.doneOn) h.doneOn - day else h.doneOn + day)
        })
    }

    fun savePhrase(phrase: Phrase) = update { d -> d.copy(phrases = d.phrases.put(phrase) { it.id }) }

    fun deletePhrase(id: String) = update { d -> d.copy(phrases = d.phrases.filterNot { it.id == id }) }

    fun saveZenMoment(moment: ZenMoment) = update { d -> d.copy(zenMoments = d.zenMoments.put(moment) { it.id }) }

    fun deleteZenMoment(id: String) = update { d -> d.copy(zenMoments = d.zenMoments.filterNot { it.id == id }) }

    fun saveIntention(intention: Intention) = update { d ->
        d.copy(intentions = d.intentions.put(intention.copy(updatedAt = System.currentTimeMillis())) { it.id })
    }

    fun deleteIntention(id: String) = update { d -> d.copy(intentions = d.intentions.filterNot { it.id == id }) }

    fun setEntryLinked(intentionId: String, entryId: String, linked: Boolean) = update { d ->
        d.copy(intentions = d.intentions.map {
            if (it.id != intentionId) it
            else it.copy(entryIds = if (linked) it.entryIds + entryId else it.entryIds - entryId)
        })
    }

    /** Replaces an earlier check from the same day. */
    fun saveCompassCheck(check: CompassCheck) = update { d ->
        d.copy(compass = (d.compass.filterNot { it.date == check.date } + check).sortedBy { it.date })
    }

    fun deleteCompassCheck(date: String) = update { d -> d.copy(compass = d.compass.filterNot { it.date == date }) }

    fun setCompassReminder(enabled: Boolean) = update { it.copy(compassReminder = enabled) }

    fun exportJson(): String = json.encodeToString(ReflectData.serializer(), _data.value)

    /** Merges a backup in; false if it could not be read. */
    fun importJson(text: String): Boolean {
        val backup = runCatching { json.decodeFromString(ReflectData.serializer(), text) }.getOrNull() ?: return false
        update { it.mergedWith(backup) }
        return true
    }

    @Synchronized
    private fun update(change: (ReflectData) -> ReflectData) {
        val next = change(_data.value)
        if (next == _data.value) return
        _data.value = next
        runCatching {
            // Written aside and swapped in, so a crash can't leave half a file.
            file.parentFile?.mkdirs()
            val temp = File(file.path + ".tmp")
            temp.writeText(json.encodeToString(ReflectData.serializer(), next))
            check(temp.renameTo(file)) { "rename failed" }
        }.onFailure { AppLogger.e(AppLogger.Category.DATABASE, "ReflectRepository", "Could not save", it) }
    }

    private fun read(): ReflectData {
        if (!file.exists()) return ReflectData()
        return runCatching { json.decodeFromString(ReflectData.serializer(), file.readText()) }.getOrElse {
            // Kept aside rather than overwritten by the next change.
            runCatching { file.copyTo(File(file.path + ".bad"), overwrite = true) }
            ReflectData()
        }
    }

    private fun <T> List<T>.put(item: T, id: (T) -> String): List<T> {
        val index = indexOfFirst { id(it) == id(item) }
        return if (index < 0) this + item else toMutableList().also { it[index] = item }
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
    }
}
