package io.github.itsmikefan.profit.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** Pure program maths, kept free of Android so it is unit-tested. */
object Program {
    /** The "gym day": before [dayStartHour] (default 04:00) still counts as the previous date. */
    fun gymDate(now: LocalDateTime, dayStartHour: Int = 4): LocalDate =
        if (now.hour < dayStartHour) now.toLocalDate().minusDays(1) else now.toLocalDate()

    /** 1-based week since the plan started. Keeps counting past the plan length (week 13, 14, …). */
    fun weekNumber(start: LocalDate, today: LocalDate): Int =
        (Math.floorDiv(ChronoUnit.DAYS.between(start, today), 7L) + 1).toInt().coerceAtLeast(1)

    /** Position of [week] inside the repeating block: with 12 weeks, week 13 is block week 1 again. */
    fun blockWeek(week: Int, weeks: Int): Int = if (weeks < 1) week else (week - 1) % weeks + 1

    /** Which run through the block [week] is in, from 1. */
    fun round(week: Int, weeks: Int): Int = if (weeks < 1) 1 else (week - 1) / weeks + 1

    /** Monday of the week containing [date]; new plans start there so week 1 lines up with Mon–Sun. */
    fun weekStart(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

    /** The first scheduled day on or after [today] (within a week) and its date. */
    fun <T> nextScheduled(days: List<T>, today: LocalDate, weekday: (T) -> Int): Pair<T, LocalDate>? =
        (0L..6L).firstNotNullOfOrNull { offset ->
            val date = today.plusDays(offset)
            days.firstOrNull { weekday(it) == date.dayOfWeek.value }?.let { it to date }
        }

    /**
     * Plan days whose date in the current program week is already behind [today] and that have no session
     * yet ([done]), oldest first. Only this program week, so a late workout keeps the week's rules.
     */
    fun <T> missed(days: List<T>, start: LocalDate, today: LocalDate, weekday: (T) -> Int, done: (T) -> Boolean): List<Pair<T, LocalDate>> {
        val from = start.plusWeeks(weekNumber(start, today) - 1L)
        return (0L until ChronoUnit.DAYS.between(from, today).coerceAtLeast(0)).flatMap { offset ->
            val date = from.plusDays(offset)
            days.filter { weekday(it) == date.dayOfWeek.value && !done(it) }.map { it to date }
        }
    }

    /** Deload weeks show half the sets, rounded up. */
    fun setsForWeek(sets: Int, setFactor: Double): Int = ceil(sets * setFactor).toInt().coerceAtLeast(1)
}
