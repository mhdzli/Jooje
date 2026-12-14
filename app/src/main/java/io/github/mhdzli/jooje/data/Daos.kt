package io.github.mhdzli.jooje.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BabyDao {
    @Query("SELECT * FROM baby ORDER BY birthDate DESC, id")
    fun observeAll(): Flow<List<Baby>>

    @Query("SELECT * FROM baby ORDER BY id")
    suspend fun getAll(): List<Baby>

    @Insert
    suspend fun insert(baby: Baby): Long

    @Update
    suspend fun update(baby: Baby)

    @Delete
    suspend fun delete(baby: Baby)
}

@Dao
interface EventDao {
    @Query("SELECT * FROM event WHERE babyId = :babyId ORDER BY startTime DESC, id DESC")
    fun observeForBaby(babyId: Long): Flow<List<Event>>

    @Query(
        "SELECT * FROM event WHERE babyId = :babyId AND type IN ('BREAST', 'BOTTLE') " +
            "ORDER BY startTime DESC LIMIT 1",
    )
    suspend fun lastFeed(babyId: Long): Event?

    @Query("SELECT * FROM event ORDER BY id")
    suspend fun getAll(): List<Event>

    @Insert
    suspend fun insert(event: Event): Long

    @Update
    suspend fun update(event: Event)

    @Delete
    suspend fun delete(event: Event)
}

@Dao
interface GrowthDao {
    @Query("SELECT * FROM growth WHERE babyId = :babyId ORDER BY date, id")
    fun observeForBaby(babyId: Long): Flow<List<Growth>>

    @Query("SELECT * FROM growth ORDER BY id")
    suspend fun getAll(): List<Growth>

    @Insert
    suspend fun insert(growth: Growth): Long

    @Update
    suspend fun update(growth: Growth)

    @Delete
    suspend fun delete(growth: Growth)
}

@Dao
interface BackupDao {
    @Query("DELETE FROM baby")
    suspend fun deleteAllBabies()

    @Insert
    suspend fun insertBabies(babies: List<Baby>)

    @Insert
    suspend fun insertEvents(events: List<Event>)

    @Insert
    suspend fun insertGrowth(growth: List<Growth>)

    /** Replaces everything in one transaction; events and growth cascade with their babies. */
    @Transaction
    suspend fun replaceAll(babies: List<Baby>, events: List<Event>, growth: List<Growth>) {
        deleteAllBabies()
        insertBabies(babies)
        insertEvents(events)
        insertGrowth(growth)
    }
}
