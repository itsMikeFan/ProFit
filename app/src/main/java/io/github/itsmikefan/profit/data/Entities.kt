package io.github.itsmikefan.profit.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.UUID

// Ids are strings (UUIDs, or "builtin:<key>" for seed rows) so export/merge works across devices.
// Weights are kg; dates are LocalDate; timestamps are epoch millis.

@Entity
data class Exercise(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String,
    val category: String,
    val instructions: List<String>,
    /** Paths inside free-exercise-db (e.g. "Hack_Squat/0.jpg") or absolute file URIs for user photos. */
    val images: List<String>,
    val incrementKg: Double,
    val isUnilateral: Boolean,
    val isBodyweight: Boolean,
    val source: String,
    val datasetId: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity
data class Plan(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val weeks: Int,
    val startDate: LocalDate,
    val isActive: Boolean,
    val isBuiltin: Boolean,
    val sourcePlanId: String?,
    val warmupNote: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(
    foreignKeys = [ForeignKey(entity = Plan::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("planId")],
)
data class PlanDay(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val name: String,
    val position: Int,
    /** ISO day of week, 1 = Monday. */
    val weekday: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(
    foreignKeys = [
        ForeignKey(entity = PlanDay::class, parentColumns = ["id"], childColumns = ["dayId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("dayId"), Index("exerciseId")],
)
data class PlannedExercise(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dayId: String,
    val exerciseId: String,
    val position: Int,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val rirMin: Int,
    val rirMax: Int,
    val restMinSec: Int,
    val restMaxSec: Int,
    /** Cards with the same group letter on a day are a superset. */
    val supersetGroup: String?,
    /** Exercise ids the user may pick instead ("hack squat or front squat"). */
    val alternatives: List<String>,
    val note: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(
    foreignKeys = [ForeignKey(entity = Plan::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("planId")],
)
data class WeekRule(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val weekFrom: Int,
    val weekTo: Int,
    /** learn, normal, deload, addVolume */
    val type: String,
    val setFactor: Double,
    val rirOverride: String?,
    val message: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)
