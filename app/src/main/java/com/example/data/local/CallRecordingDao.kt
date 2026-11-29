package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CallRecordingDao {
    @Query("SELECT * FROM call_recordings ORDER BY timestampStart DESC")
    fun observeAll(): Flow<List<CallRecordingEntity>>

    @Query(
        """
        SELECT * FROM call_recordings
        WHERE phoneNumber LIKE '%' || :query || '%'
           OR IFNULL(contactName, '') LIKE '%' || :query || '%'
           OR formattedDate LIKE '%' || :query || '%'
        ORDER BY timestampStart DESC
        """
    )
    fun searchRecordings(query: String): Flow<List<CallRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CallRecordingEntity): Long

    @Update
    suspend fun update(entity: CallRecordingEntity)

    @Delete
    suspend fun delete(entity: CallRecordingEntity)

    @Query("DELETE FROM call_recordings WHERE id = :id")
    suspend fun deleteById(id: Long)
}
