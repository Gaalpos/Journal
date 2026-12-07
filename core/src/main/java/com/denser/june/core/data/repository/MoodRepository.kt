package com.denser.june.core.data.repository

import com.denser.june.core.data.database.mood.MoodDao
import com.denser.june.core.data.database.mood.toDomain
import com.denser.june.core.data.database.mood.toEntity
import com.denser.june.core.domain.model.MoodCheckIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Emotional check-ins. Kept on this device; not part of cloud sync. */
class MoodRepository(private val dao: MoodDao) {

    /** Newest first. */
    fun observeCheckIns(): Flow<List<MoodCheckIn>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getCheckIn(id: String): MoodCheckIn? = dao.getById(id)?.toDomain()

    suspend fun save(checkIn: MoodCheckIn) = dao.upsert(checkIn.toEntity())

    suspend fun delete(id: String) = dao.deleteById(id)
}
