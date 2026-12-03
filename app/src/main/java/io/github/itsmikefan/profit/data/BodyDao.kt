package io.github.itsmikefan.profit.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Body weight and reminders. */
@Dao
interface BodyDao {
    @Query("SELECT * FROM BodyWeight ORDER BY date")
    fun weights(): Flow<List<BodyWeight>>

    @Query("SELECT * FROM BodyWeight WHERE date = :date LIMIT 1")
    suspend fun weightOn(date: LocalDate): BodyWeight?

    /** One entry per day: the unique date index makes a second log replace the first. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun logWeight(weight: BodyWeight)

    @Query("SELECT * FROM Reminder ORDER BY minuteOfDay")
    fun reminders(): Flow<List<Reminder>>

    @Query("SELECT * FROM Reminder")
    suspend fun allReminders(): List<Reminder>

    @Query("SELECT * FROM Reminder WHERE id = :id")
    suspend fun reminder(id: String): Reminder?

    @Query("SELECT COUNT(*) FROM Reminder")
    suspend fun reminderCount(): Int

    @Upsert
    suspend fun upsertReminder(reminder: Reminder)

    @Insert
    suspend fun insertReminders(items: List<Reminder>)

    @Delete
    suspend fun deleteReminder(reminder: Reminder)
}
