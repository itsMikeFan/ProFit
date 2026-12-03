package io.github.itsmikefan.profit.core

import kotlin.math.abs

data class Macros(val kcal: Double, val protein: Double, val carbs: Double, val fat: Double) {
    operator fun plus(o: Macros) = Macros(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)
    operator fun times(f: Double) = Macros(kcal * f, protein * f, carbs * f, fat * f)

    companion object {
        val ZERO = Macros(0.0, 0.0, 0.0, 0.0)
    }
}

/** Pure food maths, unit-tested. */
object Nutrition {
    /** Macros of [grams] of a food given per-100 g values. */
    fun forGrams(per100: Macros, grams: Double): Macros = per100 * (grams / 100.0)

    sealed interface Check {
        data object Ok : Check
        /** Saving is allowed; shown as a warning (fibre and alcohol cause gaps). */
        data class KcalMismatch(val expected: Double) : Check
        data class Invalid(val reason: Reason) : Check
    }

    enum class Reason { Negative, OverHundred }

    /** Spec 6.2: macros ≥ 0, P + C + F ≤ 100 g per 100 g, warn when kcal is off 4/4/9 by more than 15%. */
    fun check(per100: Macros): Check {
        if (listOf(per100.kcal, per100.protein, per100.carbs, per100.fat).any { it < 0 }) return Check.Invalid(Reason.Negative)
        if (per100.protein + per100.carbs + per100.fat > 100.0 + 1e-9) return Check.Invalid(Reason.OverHundred)
        val expected = 4 * per100.protein + 4 * per100.carbs + 9 * per100.fat
        val base = maxOf(expected, per100.kcal)
        if (base > 0 && abs(per100.kcal - expected) / base > 0.15) return Check.KcalMismatch(expected)
        return Check.Ok
    }

    /** "12", "12.5": one decimal at most, no trailing zero. */
    fun fmt(v: Double): String {
        val r = Math.round(v * 10) / 10.0
        return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
    }

    /** FTS4 prefix query from free text ("greek yog" → "greek* yog*"); null when nothing searchable is left. */
    fun ftsQuery(text: String): String? =
        text.lowercase().split(Regex("[^\\p{L}\\p{Nd}]+")).filter { it.isNotBlank() }
            .joinToString(" ") { "$it*" }.ifBlank { null }
}
