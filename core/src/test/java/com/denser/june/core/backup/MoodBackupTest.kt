package com.denser.june.core.backup

import com.denser.june.core.data.database.mood.MoodCheckInEntity
import com.denser.june.core.data.database.mood.MoodDao
import com.denser.june.core.data.repository.MoodRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodBackupTest {

    private class FakeMoodDao : MoodDao {
        val rows = MutableStateFlow<Map<String, MoodCheckInEntity>>(emptyMap())
        override fun observeAll(): Flow<List<MoodCheckInEntity>> =
            rows.map { it.values.sortedByDescending { e -> e.dateTime } }
        override suspend fun getById(id: String) = rows.value[id]
        override suspend fun upsert(entity: MoodCheckInEntity) { rows.value = rows.value + (entity.id to entity) }
        override suspend fun deleteById(id: String) { rows.value = rows.value - id }
    }

    private fun checkIn(id: String, updatedAt: Long, valence: Int = 1) = MoodCheckInEntity(
        id = id, dateTime = 1_000L, kind = "Moment", valence = valence,
        emotions = "Happy,c_mine", factors = "Sport", note = "hola", createdAt = 1L, updatedAt = updatedAt
    )

    @Test
    fun checkInsRoundTripThroughBackup() = runTest {
        val source = FakeMoodDao().apply { upsert(checkIn("a", 5)); upsert(checkIn("b", 5, valence = 3)) }
        val json = MoodRepository(source).exportJson()

        val target = FakeMoodDao()
        assertEquals(2, MoodRepository(target).importJson(json))
        assertEquals(source.rows.value, target.rows.value)
    }

    @Test
    fun restoreKeepsNewerLocalEdits() = runTest {
        val json = MoodRepository(FakeMoodDao().apply { upsert(checkIn("a", 5, valence = -1)) }).exportJson()
        val target = FakeMoodDao().apply { upsert(checkIn("a", 9, valence = 2)) }
        assertEquals(0, MoodRepository(target).importJson(json))
        assertEquals(2, target.rows.value.getValue("a").valence)
    }
}
