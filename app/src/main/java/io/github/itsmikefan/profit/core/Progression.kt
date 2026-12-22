package io.github.itsmikefan.profit.core

/** One past session of an exercise: its working sets, in order. */
data class PastSession(val sets: List<SetValues>)

data class Suggestion(
    /** Weight to put in set 1, or null when there is no history to go on. */
    val weightKg: Double?,
    val kind: Kind,
    /** Reps to beat from last time (for [Kind.Beat]). */
    val repsToBeat: List<Int> = emptyList(),
    val stalled: Boolean = false,
) {
    enum class Kind { NoHistory, Increase, Beat, Deload, Learn }
}

/** Double progression from spec 4.6. Pure, so every rule is unit-tested. */
object Progression {
    /**
     * @param history newest first, deload sessions already removed.
     * @param weekType the current week's rule type: "learn", "normal", "deload" or "addVolume".
     * @param canAddWeight false for a bodyweight exercise done at home: until some weight is logged, more reps are the only way up.
     */
    fun suggest(history: List<PastSession>, repMax: Int, incrementKg: Double, weekType: String?, canAddWeight: Boolean = true): Suggestion {
        val last = history.firstOrNull { it.sets.isNotEmpty() } ?: return Suggestion(null, Suggestion.Kind.NoHistory)
        val top = last.sets.maxOf { it.weightKg }
        val atTop = last.sets.filter { it.weightKg == top }
        return when {
            weekType == "deload" -> Suggestion(top, Suggestion.Kind.Deload)
            weekType == "learn" -> Suggestion(top, Suggestion.Kind.Learn, atTop.map { it.reps })
            last.sets.all { it.reps >= repMax } && (canAddWeight || top > 0) ->
                Suggestion(Workout.step(top, incrementKg, 1), Suggestion.Kind.Increase, stalled = stalled(history))
            else -> Suggestion(top, Suggestion.Kind.Beat, atTop.map { it.reps }, stalled(history))
        }
    }

    /** The best set (by e1RM) has not improved over the last 3 sessions. */
    fun stalled(history: List<PastSession>): Boolean {
        // Best e1RM, then most reps: bodyweight sets are saved as 0 kg added, so their e1RM is always 0.
        val bests = history.filter { it.sets.isNotEmpty() }.take(4)
            .map { s -> s.sets.maxOf { Workout.e1rm(it.weightKg, it.reps) } to s.sets.maxOf { it.reps } }
        if (bests.size < 4) return false
        // bests[0] is newest; stalled when none of the last 3 beat the session before them.
        val (baseE, baseReps) = bests[3]
        return bests.take(3).none { (e, reps) -> e > baseE + 1e-9 || (e >= baseE - 1e-9 && reps > baseReps) }
    }
}
