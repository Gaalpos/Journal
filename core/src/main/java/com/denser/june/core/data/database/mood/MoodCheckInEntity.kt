package com.denser.june.core.data.database.mood

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.denser.june.core.domain.model.Emotion
import com.denser.june.core.domain.model.MoodCheckIn
import com.denser.june.core.domain.model.MoodFactor
import com.denser.june.core.domain.model.MoodKind
import com.denser.june.core.domain.model.MoodValence

/**
 * Emotions and factors are stored as comma-separated enum names, so new ones can be
 * added later without a migration; unknown names are skipped when reading.
 */
@Entity(tableName = "mood_checkins", indices = [Index("dateTime")])
data class MoodCheckInEntity(
    @PrimaryKey val id: String,
    val dateTime: Long,
    val kind: String,
    val valence: Int,
    val emotions: String,
    val factors: String,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

fun MoodCheckInEntity.toDomain() = MoodCheckIn(
    id = id,
    dateTime = dateTime,
    kind = MoodKind.entries.firstOrNull { it.name == kind } ?: MoodKind.Moment,
    valence = MoodValence.fromScore(valence),
    emotions = emotions.split(',').mapNotNull { name -> Emotion.entries.firstOrNull { it.name == name } },
    factors = factors.split(',').mapNotNull { name -> MoodFactor.entries.firstOrNull { it.name == name } },
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun MoodCheckIn.toEntity() = MoodCheckInEntity(
    id = id,
    dateTime = dateTime,
    kind = kind.name,
    valence = valence.score,
    emotions = emotions.joinToString(",") { it.name },
    factors = factors.joinToString(",") { it.name },
    note = note?.takeIf { it.isNotBlank() },
    createdAt = createdAt,
    updatedAt = updatedAt,
)
