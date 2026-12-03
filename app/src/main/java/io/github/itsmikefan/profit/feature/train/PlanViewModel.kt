package io.github.itsmikefan.profit.feature.train

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.data.DayWithExercises
import io.github.itsmikefan.profit.data.Exercise
import io.github.itsmikefan.profit.data.Plan
import io.github.itsmikefan.profit.data.WeekRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

data class PlanState(
    val plan: Plan,
    val today: LocalDate,
    val week: Int,
    val rules: List<WeekRule>,
    val days: List<DayWithExercises>,
    val exercises: Map<String, Exercise>,
) {
    val rule: WeekRule? get() = ruleFor(week)
    val next: Pair<DayWithExercises, LocalDate>? get() = Program.nextScheduled(days, today) { it.day.weekday }
    fun ruleFor(week: Int): WeekRule? = rules.firstOrNull { week in it.weekFrom..it.weekTo }
}

/** Active plan, shared by the Today and Train tabs. Emits null until the seed is loaded. */
class PlanViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = (app as ProFitApplication).db.training()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<PlanState?> = dao.activePlan().flatMapLatest<Plan?, PlanState?> { plan ->
        if (plan == null) return@flatMapLatest flowOf(null)
        combine(dao.days(plan.id), dao.weekRules(plan.id), dao.exercises()) { days, rules, exercises ->
            val today = Program.gymDate(LocalDateTime.now())
            PlanState(
                plan = plan,
                today = today,
                week = Program.weekNumber(plan.startDate, today, plan.weeks),
                rules = rules,
                days = days.map { d -> d.copy(exercises = d.exercises.sortedBy { it.planned.position }) },
                exercises = exercises.associateBy { it.id },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
