package com.denser.june.core.domain.model

import androidx.annotation.StringRes
import com.denser.june.core.R
import kotlinx.serialization.Serializable

/** One emotional check-in: how you feel, which emotions, and what is behind them. */
data class MoodCheckIn(
    val id: String,
    /** For [MoodKind.Moment] the moment itself; for [MoodKind.Day] any time on that day. */
    val dateTime: Long,
    val kind: MoodKind,
    val valence: MoodValence,
    val emotions: List<Emotion>,
    val factors: List<MoodFactor>,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

enum class MoodKind(@param:StringRes val label: Int) {
    /** How you feel right now. */
    Moment(R.string.mood_kind_moment),
    /** Looking back on a whole day. */
    Day(R.string.mood_kind_day),
}

/** Overall feeling, from very unpleasant to very pleasant. */
enum class MoodValence(val score: Int, val emoji: String, @param:StringRes val label: Int, val color: Long) {
    VeryUnpleasant(-2, "😞", R.string.mood_valence_very_unpleasant, 0xFF7E57C2),
    Unpleasant(-1, "🙁", R.string.mood_valence_unpleasant, 0xFF5C8FD6),
    Neutral(0, "😐", R.string.mood_valence_neutral, 0xFF8E9AA6),
    Pleasant(1, "🙂", R.string.mood_valence_pleasant, 0xFF4CAF7D),
    VeryPleasant(2, "😄", R.string.mood_valence_very_pleasant, 0xFFF2A93B);

    companion object {
        fun fromScore(score: Int): MoodValence =
            entries.firstOrNull { it.score == score } ?: Neutral
    }
}

/** [pleasantness] is +1 for pleasant emotions, -1 for unpleasant ones and 0 for mixed. */
enum class Emotion(val emoji: String, @param:StringRes val label: Int, val pleasantness: Int) {
    Happy("😊", R.string.emotion_happy, 1),
    Grateful("🙏", R.string.emotion_grateful, 1),
    Calm("😌", R.string.emotion_calm, 1),
    Relaxed("🛋️", R.string.emotion_relaxed, 1),
    Proud("😎", R.string.emotion_proud, 1),
    Excited("🤩", R.string.emotion_excited, 1),
    Loved("🥰", R.string.emotion_loved, 1),
    Hopeful("🌱", R.string.emotion_hopeful, 1),
    Confident("💪", R.string.emotion_confident, 1),
    Inspired("✨", R.string.emotion_inspired, 1),
    Nostalgic("🥹", R.string.emotion_nostalgic, 0),
    Surprised("😮", R.string.emotion_surprised, 0),
    Confused("😕", R.string.emotion_confused, 0),
    Indifferent("😶", R.string.emotion_indifferent, 0),
    Bored("🥱", R.string.emotion_bored, -1),
    Tired("😴", R.string.emotion_tired, -1),
    Worried("😟", R.string.emotion_worried, -1),
    Anxious("😰", R.string.emotion_anxious, -1),
    Stressed("😫", R.string.emotion_stressed, -1),
    Overwhelmed("🤯", R.string.emotion_overwhelmed, -1),
    Sad("😢", R.string.emotion_sad, -1),
    Lonely("🥺", R.string.emotion_lonely, -1),
    Frustrated("😤", R.string.emotion_frustrated, -1),
    Angry("😠", R.string.emotion_angry, -1),
}

/** What is making you feel this way. */
enum class MoodFactor(val emoji: String, @param:StringRes val label: Int) {
    Work("💼", R.string.mood_factor_work),
    Studies("📚", R.string.mood_factor_studies),
    Family("👨‍👩‍👧", R.string.mood_factor_family),
    Friends("🫂", R.string.mood_factor_friends),
    Partner("❤️", R.string.mood_factor_partner),
    Health("🩺", R.string.mood_factor_health),
    Sport("🏃", R.string.mood_factor_sport),
    Sleep("🛌", R.string.mood_factor_sleep),
    Food("🍽️", R.string.mood_factor_food),
    Weather("🌦️", R.string.mood_factor_weather),
    Money("💰", R.string.mood_factor_money),
    Hobbies("🎨", R.string.mood_factor_hobbies),
    SelfCare("🛀", R.string.mood_factor_self_care),
    Home("🏠", R.string.mood_factor_home),
    Travel("✈️", R.string.mood_factor_travel),
    Music("🎵", R.string.mood_factor_music),
    SocialMedia("📱", R.string.mood_factor_social_media),
    News("📰", R.string.mood_factor_news),
    Pets("🐾", R.string.mood_factor_pets),
}

/**
 * A mood attached to a journal entry, like its images or location. Emotions and factors
 * are kept as enum names so unknown ones (from a newer app version) are skipped, not lost
 * on read.
 */
@Serializable
data class JournalMood(
    val valence: Int,
    val emotions: List<String> = emptyList(),
    val factors: List<String> = emptyList(),
) {
    val valenceLevel: MoodValence get() = MoodValence.fromScore(valence)
    val emotionList: List<Emotion>
        get() = emotions.mapNotNull { name -> Emotion.entries.firstOrNull { it.name == name } }
    val factorList: List<MoodFactor>
        get() = factors.mapNotNull { name -> MoodFactor.entries.firstOrNull { it.name == name } }

    companion object {
        fun of(valence: MoodValence, emotions: List<Emotion>, factors: List<MoodFactor>) = JournalMood(
            valence = valence.score,
            emotions = emotions.map { it.name },
            factors = factors.map { it.name },
        )
    }
}
