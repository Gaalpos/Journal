package com.denser.june.core.domain.model

import android.content.Context
import androidx.annotation.StringRes
import kotlinx.serialization.Serializable

enum class MoodOptionType { Emotion, Factor }

/**
 * An emotion or a reason ("what is making you feel this way") as the user sees it: one of
 * the built-in ones, maybe renamed or with another emoji, or one the user added. Check-ins
 * and entry moods store [id]; built-in ids are the [Emotion]/[MoodFactor] enum names.
 */
data class MoodOption(
    val id: String,
    val type: MoodOptionType,
    val emoji: String,
    /** Set when the user renamed it, or for ones the user added. */
    val customName: String?,
    @param:StringRes val defaultLabel: Int?,
    /** +1 pleasant, -1 unpleasant, 0 mixed. Emotions only. */
    val pleasantness: Int = 0,
    val isBuiltIn: Boolean,
    val isHidden: Boolean = false,
) {
    fun label(context: Context): String =
        customName?.takeIf { it.isNotBlank() } ?: defaultLabel?.let(context::getString) ?: id

    companion object {
        fun unknown(id: String, type: MoodOptionType) = MoodOption(
            id = id, type = type, emoji = "❔", customName = id, defaultLabel = null, isBuiltIn = false
        )
    }
}

data class MoodOptions(
    val emotions: List<MoodOption> = defaultEmotions(),
    val factors: List<MoodOption> = defaultFactors(),
) {
    private val emotionById = emotions.associateBy { it.id }
    private val factorById = factors.associateBy { it.id }

    fun emotion(id: String): MoodOption = emotionById[id] ?: MoodOption.unknown(id, MoodOptionType.Emotion)
    fun factor(id: String): MoodOption = factorById[id] ?: MoodOption.unknown(id, MoodOptionType.Factor)
    fun emotions(ids: List<String>): List<MoodOption> = ids.map(::emotion)
    fun factors(ids: List<String>): List<MoodOption> = ids.map(::factor)
    fun of(type: MoodOptionType) = if (type == MoodOptionType.Emotion) emotions else factors

    companion object {
        fun defaultEmotions() = Emotion.entries.map {
            MoodOption(it.name, MoodOptionType.Emotion, it.emoji, null, it.label, it.pleasantness, isBuiltIn = true)
        }
        fun defaultFactors() = MoodFactor.entries.map {
            MoodOption(it.name, MoodOptionType.Factor, it.emoji, null, it.label, 0, isBuiltIn = true)
        }
    }
}

/** What is saved: changes to built-in options and the user's own, in order. */
@Serializable
data class MoodOptionRecord(
    val id: String,
    val type: String,
    val emoji: String? = null,
    val name: String? = null,
    val pleasantness: Int? = null,
    val hidden: Boolean = false,
    val builtIn: Boolean = false,
)
