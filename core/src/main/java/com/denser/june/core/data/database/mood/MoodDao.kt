package com.denser.june.core.data.database.mood

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodDao {
    @Query("SELECT * FROM mood_checkins ORDER BY dateTime DESC")
    fun observeAll(): Flow<List<MoodCheckInEntity>>

    @Query("SELECT * FROM mood_checkins WHERE id = :id")
    suspend fun getById(id: String): MoodCheckInEntity?

    @Upsert
    suspend fun upsert(entity: MoodCheckInEntity)

    @Query("DELETE FROM mood_checkins WHERE id = :id")
    suspend fun deleteById(id: String)
}
