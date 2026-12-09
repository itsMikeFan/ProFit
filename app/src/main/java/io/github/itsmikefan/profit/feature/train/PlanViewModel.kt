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
import io.github.itsmikefan.profit.data.WorkoutSession
import io.github.itsmikefan.profit.data.forWeek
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
    /** Sessions from the last week, to tell which plan days are already done. */
    val recent: List<WorkoutSession> = emptyList(),
) {
    /** Plan days earlier this program week with no session yet, which can be done today instead. */
    val missed: List<Pair<DayWithExercises, LocalDate>> get() {
        val weekFrom = plan.startDate.plusWeeks(week - 1L)
        val done = recent.filter { it.date >= weekFrom }.mapNotNull { it.dayId }.toSet()
        return Program.missed(days, plan.startDate, today, { it.day.weekday }) { it.day.id in done }
    }
    val rule: WeekRule? get() = ruleFor(week)
    val next: Pair<DayWithExercises, LocalDate>? get() = Program.nextScheduled(days, today) { it.day.weekday }
    fun ruleFor(week: Int): WeekRule? = rules.forWeek(week)
    /** Program week a given date falls in (the next workout can be in next week). */
    fun weekOf(date: LocalDate): Int = Program.weekNumber(plan.startDate, date)
    val blockWeek: Int get() = Program.blockWeek(week, plan.weeks)
    val round: Int get() = Program.round(week, plan.weeks)
}

/** Active plan, shared by the Today and Train tabs. Emits null until the seed is loaded. */
class PlanViewModel(app: Application) : AndroidViewModel(app) {
    private val profit = app as ProFitApplication
    private val dao = profit.db.training()

    /** Today's session, if one was started or a set was logged today. */
    val todaySession: StateFlow<WorkoutSession?> = profit.db.sessions()
        .latestOnFlow(Program.gymDate(LocalDateTime.now()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Starts (or joins) today's session for [day] and returns its id. */
    suspend fun start(s: PlanState, day: DayWithExercises): String = profit.sessions.startPlanned(s.plan, day, s.week, s.today)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<PlanState?> = dao.activePlan().flatMapLatest<Plan?, PlanState?> { plan ->
        if (plan == null) return@flatMapLatest flowOf(null)
        val since = Program.gymDate(LocalDateTime.now()).minusDays(7)
        combine(dao.days(plan.id), dao.weekRules(plan.id), dao.exercises(), profit.db.sessions().sessionsSince(since)) { days, rules, exercises, recent ->
            val today = Program.gymDate(LocalDateTime.now())
            PlanState(
                plan = plan,
                today = today,
                week = Program.weekNumber(plan.startDate, today),
                rules = rules,
                days = days.map { d -> d.copy(exercises = d.exercises.sortedBy { it.planned.position }) },
                exercises = exercises.associateBy { it.id },
                recent = recent,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
