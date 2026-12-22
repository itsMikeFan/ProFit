package io.github.itsmikefan.profit.core

import kotlin.math.max
import kotlin.math.roundToLong

data class SetValues(val weightKg: Double, val reps: Int)

data class SlotTargets(val sets: Int, val repMin: Int, val repMax: Int, val restSec: Int)

/** Pure set-logging maths, unit-tested. */
object Workout {
    /** Epley estimated one-rep max. */
    fun e1rm(weightKg: Double, reps: Int): Double = if (reps <= 0) 0.0 else weightKg * (1 + reps / 30.0)

    /**
     * Pre-fill for an unsaved row: the set just above it in this session, else last time's set at the
     * same position, else last time's first set, else empty weight and the bottom of the rep range.
     */
    fun prefill(index: Int, previousRow: SetValues?, lastTime: List<SetValues>, repMin: Int?): SetValues =
        previousRow ?: lastTime.getOrNull(index) ?: lastTime.firstOrNull() ?: SetValues(0.0, repMin ?: 8)

    /** Sets, lowest and highest reps, and rest seconds typed in the workout editor; null while any of them makes no sense. */
    fun parseTargets(sets: String, repMin: String, repMax: String, restSec: String): SlotTargets? {
        fun int(text: String, range: IntRange) = text.trim().toIntOrNull()?.takeIf { it in range }
        val lo = int(repMin, 1..999) ?: return null
        return SlotTargets(int(sets, 1..20) ?: return null, lo, int(repMax, lo..999) ?: return null, int(restSec, 0..3600) ?: return null)
    }

    /** One stepper press, never below zero, rounded to 0.01 to avoid float drift. */
    fun step(value: Double, increment: Double, direction: Int): Double =
        max(0.0, ((value + direction * increment) * 100).roundToLong() / 100.0)

    /** Working-set volume (kg x reps); warm-ups do not count. */
    fun volume(sets: List<Pair<String, SetValues>>): Double =
        sets.filter { it.first != "warmup" }.sumOf { it.second.weightKg * it.second.reps }

    /** Load actually moved: for bodyweight exercises [weightKg] is the added weight, so body weight goes on top (when known). */
    fun load(weightKg: Double, bodyweightKg: Double?): Double = ((weightKg + (bodyweightKg ?: 0.0)) * 100).roundToLong() / 100.0

    /**
     * "80 × 5". Bodyweight exercises: "78 (BW) × 3", "83 (BW+5) × 3", or "BW × 3" / "BW+5 × 3" with no
     * weigh-in logged yet.
     */
    fun formatSet(weightKg: Double, reps: Int, bodyweight: Boolean, bodyweightKg: Double?): String {
        if (!bodyweight) return "${formatKg(weightKg)} × $reps"
        val bw = if (weightKg == 0.0) "BW" else "BW+${formatKg(weightKg)}"
        return if (bodyweightKg == null) "$bw × $reps" else "${formatKg(load(weightKg, bodyweightKg))} ($bw) × $reps"
    }

    /** "80", "82.5", "1.25". */
    fun formatKg(kg: Double): String =
        if (kg % 1.0 == 0.0) kg.toLong().toString() else kg.toBigDecimal().stripTrailingZeros().toPlainString()

    /** "90", "1:30" or "1:30.0" style input to seconds; null when it cannot be read. */
    fun parseSeconds(text: String): Int? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val parts = t.split(":")
        return when (parts.size) {
            1 -> parts[0].toIntOrNull()
            2 -> {
                val m = parts[0].toIntOrNull() ?: return null
                val s = parts[1].toIntOrNull() ?: return null
                if (s in 0..59) m * 60 + s else null
            }
            else -> null
        }?.takeIf { it >= 0 }
    }

    /** "1:05" for 65 seconds. */
    fun formatSeconds(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)

    /** Weekly sets per muscle: a set counts 1 for each primary muscle and 0.5 for each secondary one. */
    fun setsPerMuscle(rows: List<Pair<List<String>, List<String>>>): Map<String, Double> {
        val out = mutableMapOf<String, Double>()
        rows.forEach { (primary, secondary) ->
            primary.forEach { out[it] = (out[it] ?: 0.0) + 1.0 }
            secondary.forEach { out[it] = (out[it] ?: 0.0) + 0.5 }
        }
        return out
    }
}
