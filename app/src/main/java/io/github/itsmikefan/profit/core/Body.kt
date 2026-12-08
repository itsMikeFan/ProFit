package io.github.itsmikefan.profit.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Body-weight maths and the weekly check-in rules from the research doc. Pure, so it is unit-tested. */
object Body {
    /** Research-doc gain target per week, used for the chart band. */
    const val GAIN_MIN = 0.35
    const val GAIN_MAX = 0.5

    /** Body weight on [date]: the last weigh-in on or before it, else the first one after; null with none. Input sorted by date. */
    fun weightOn(points: List<Pair<LocalDate, Double>>, date: LocalDate): Double? =
        (points.lastOrNull { it.first <= date } ?: points.firstOrNull())?.second

    /** Trailing [days]-day average of the logged weights, one point per logged day. Input sorted by date. */
    fun movingAverage(points: List<Pair<LocalDate, Double>>, days: Long = 7): List<Pair<LocalDate, Double>> =
        points.map { (date, _) ->
            date to points.filter { it.first <= date && it.first > date.minusDays(days) }.map { it.second }.average()
        }

    /** Target band (low, high) on [date] for a bulk that started at [startKg] on [start]. */
    fun band(start: LocalDate, startKg: Double, date: LocalDate): Pair<Double, Double> {
        val weeks = ChronoUnit.DAYS.between(start, date) / 7.0
        return startKg + GAIN_MIN * weeks to startKg + GAIN_MAX * weeks
    }

    sealed interface Advice {
        /** Fewer than three complete weeks with weigh-ins. */
        data object NotEnoughData : Advice
        data class OnTrack(val gainPerWeek: Double) : Advice
        data class AddKcal(val gainPerWeek: Double) : Advice
        data class RemoveKcal(val gainPerWeek: Double) : Advice
    }

    /**
     * Compares the last two complete weeks (Mon–Sun) before [today] with the week before each.
     * Under +0.25 kg/week twice → add 150–200 kcal; over +0.6 kg/week twice → remove 150–200 kcal,
     * except while the first of those two weeks is still in weeks 1–2 of the bulk (water and glycogen).
     */
    fun checkIn(weights: List<Pair<LocalDate, Double>>, today: LocalDate, bulkStart: LocalDate): Advice {
        val thisMonday = Program.weekStart(today)
        val avg = (1L..3L).map { back ->
            val from = thisMonday.minusWeeks(back)
            weights.filter { it.first >= from && it.first < from.plusWeeks(1) }.map { it.second }
                .takeIf { it.isNotEmpty() }?.average() ?: return Advice.NotEnoughData
        } // [last week, 2 weeks ago, 3 weeks ago]
        val gainLast = avg[0] - avg[1]
        val gainBefore = avg[1] - avg[2]
        val earlyBulk = ChronoUnit.WEEKS.between(Program.weekStart(bulkStart), thisMonday.minusWeeks(2)) < 2
        return when {
            gainLast < 0.25 && gainBefore < 0.25 -> Advice.AddKcal(gainLast)
            gainLast > 0.6 && gainBefore > 0.6 && !earlyBulk -> Advice.RemoveKcal(gainLast)
            else -> Advice.OnTrack(gainLast)
        }
    }
}

/** When a reminder should next fire. */
object ReminderTime {
    /** Next time after [now] at [minuteOfDay] on one of [days] (ISO, 1 = Monday); null when no days are set. */
    fun next(minuteOfDay: Int, days: List<Int>, now: LocalDateTime): LocalDateTime? {
        if (days.isEmpty()) return null
        val today = now.toLocalDate()
        return (0L..7L).map { today.plusDays(it).atStartOfDay().plusMinutes(minuteOfDay.toLong()) }
            .firstOrNull { it.isAfter(now) && it.dayOfWeek.value in days }
    }
}
