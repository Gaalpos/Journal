package com.denser.june.core.data.repository

import com.denser.june.core.data.database.mood.MoodDao
import com.denser.june.core.data.database.mood.toDomain
import com.denser.june.core.data.database.mood.toEntity
import com.denser.june.core.domain.model.MoodCheckIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.denser.june.core.data.database.mood.MoodCheckInEntity

/** Emotional check-ins. Kept on this device; not part of cloud sync. */
class MoodRepository(private val dao: MoodDao) {

    /** Newest first. */
    fun observeCheckIns(): Flow<List<MoodCheckIn>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getCheckIn(id: String): MoodCheckIn? = dao.getById(id)?.toDomain()

    suspend fun save(checkIn: MoodCheckIn) = dao.upsert(checkIn.toEntity())

    suspend fun delete(id: String) = dao.deleteById(id)

    /** Every check-in, for backups. */
    suspend fun exportJson(): String =
        backupJson.encodeToString(dao.observeAll().first().map { it.toBackup() })

    /**
     * Restores check-ins from a backup: new ones are added, and one already here is
     * replaced only if the backup's copy was edited later. Returns how many were written.
     */
    suspend fun importJson(text: String): Int {
        val records = runCatching { backupJson.decodeFromString<List<MoodCheckInBackup>>(text) }.getOrNull() ?: return 0
        var written = 0
        records.forEach { record ->
            val existing = dao.getById(record.id)
            if (existing == null || record.updatedAt > existing.updatedAt) {
                dao.upsert(record.toEntity())
                written++
            }
        }
        return written
    }

    private companion object {
        val backupJson = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
private data class MoodCheckInBackup(
    val id: String,
    val dateTime: Long,
    val kind: String,
    val valence: Int,
    val emotions: List<String> = emptyList(),
    val factors: List<String> = emptyList(),
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toEntity() = MoodCheckInEntity(
        id = id, dateTime = dateTime, kind = kind, valence = valence,
        emotions = emotions.joinToString(","), factors = factors.joinToString(","),
        note = note, createdAt = createdAt, updatedAt = updatedAt
    )
}

private fun MoodCheckInEntity.toBackup() = MoodCheckInBackup(
    id = id, dateTime = dateTime, kind = kind, valence = valence,
    emotions = emotions.split(',').filter { it.isNotBlank() },
    factors = factors.split(',').filter { it.isNotBlank() },
    note = note, createdAt = createdAt, updatedAt = updatedAt
)
