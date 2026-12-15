package com.denser.june.core.data.repository

import android.content.Context
import com.denser.june.core.domain.model.MoodOption
import com.denser.june.core.domain.model.MoodOptionRecord
import com.denser.june.core.domain.model.MoodOptionType
import com.denser.june.core.domain.model.MoodOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * The emotions and reasons offered when logging a mood: the built-in ones (which can be
 * renamed, given another emoji or hidden) followed by the user's own. Kept in a small JSON
 * file. Options are hidden rather than deleted, so past check-ins keep their names.
 */
class MoodOptionsRepository(context: Context) {
    private val file = File(context.filesDir, "mood_options.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private var records: List<MoodOptionRecord> = read()
    private val _options = MutableStateFlow(build(records))
    val options: StateFlow<MoodOptions> = _options.asStateFlow()

    /** Adds one of the user's own and returns its id. */
    @Synchronized
    fun add(type: MoodOptionType, emoji: String, name: String, pleasantness: Int = 0): String {
        val id = "c_" + UUID.randomUUID().toString().replace("-", "").take(12)
        save(records + MoodOptionRecord(id, type.name, emoji.trim(), name.trim(), pleasantness, builtIn = false))
        return id
    }

    /** A blank [name] keeps a built-in's own (translated) name. */
    @Synchronized
    fun update(option: MoodOption, emoji: String, name: String, pleasantness: Int) {
        put(
            recordFor(option).copy(
                emoji = emoji.trim().ifBlank { null },
                name = name.trim().ifBlank { null },
                pleasantness = pleasantness,
            )
        )
    }

    @Synchronized
    fun setHidden(option: MoodOption, hidden: Boolean) = put(recordFor(option).copy(hidden = hidden))

    /** Built-in only: back to its original name and emoji. */
    @Synchronized
    fun reset(option: MoodOption) {
        if (!option.isBuiltIn) return
        save(records.filterNot { it.id == option.id && it.type == option.type.name })
    }

    /** For backups: the saved file's contents. */
    fun exportJson(): String = json.encodeToString(records)

    /** Restores from a backup: the backup's entries win, ones only here are kept. */
    @Synchronized
    fun importJson(text: String) {
        val incoming = runCatching { json.decodeFromString<List<MoodOptionRecord>>(text) }.getOrNull() ?: return
        val keys = incoming.map { it.id to it.type }.toSet()
        save(records.filterNot { (it.id to it.type) in keys } + incoming)
    }

    private fun recordFor(option: MoodOption): MoodOptionRecord =
        records.firstOrNull { it.id == option.id && it.type == option.type.name }
            ?: MoodOptionRecord(option.id, option.type.name, builtIn = option.isBuiltIn)

    private fun put(record: MoodOptionRecord) {
        val index = records.indexOfFirst { it.id == record.id && it.type == record.type }
        save(if (index >= 0) records.toMutableList().also { it[index] = record } else records + record)
    }

    private fun save(next: List<MoodOptionRecord>) {
        records = next
        runCatching { file.writeText(json.encodeToString(next)) }
        _options.value = build(next)
    }

    private fun read(): List<MoodOptionRecord> =
        runCatching { json.decodeFromString<List<MoodOptionRecord>>(file.readText()) }.getOrDefault(emptyList())

    private fun build(records: List<MoodOptionRecord>): MoodOptions {
        fun merge(type: MoodOptionType, defaults: List<MoodOption>): List<MoodOption> {
            val mine = records.filter { it.type == type.name }
            val byId = mine.associateBy { it.id }
            val builtIn = defaults.map { d ->
                val r = byId[d.id] ?: return@map d
                d.copy(
                    emoji = r.emoji?.ifBlank { null } ?: d.emoji,
                    customName = r.name?.ifBlank { null },
                    pleasantness = r.pleasantness ?: d.pleasantness,
                    isHidden = r.hidden,
                )
            }
            val custom = mine.filter { !it.builtIn && defaults.none { d -> d.id == it.id } }.map { r ->
                MoodOption(
                    id = r.id, type = type, emoji = r.emoji ?: "🙂", customName = r.name,
                    defaultLabel = null, pleasantness = r.pleasantness ?: 0,
                    isBuiltIn = false, isHidden = r.hidden
                )
            }
            return builtIn + custom
        }
        return MoodOptions(
            emotions = merge(MoodOptionType.Emotion, MoodOptions.defaultEmotions()),
            factors = merge(MoodOptionType.Factor, MoodOptions.defaultFactors()),
        )
    }
}
