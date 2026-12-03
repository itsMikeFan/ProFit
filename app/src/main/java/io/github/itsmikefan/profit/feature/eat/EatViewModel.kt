package io.github.itsmikefan.profit.feature.eat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.data.DailyTarget
import io.github.itsmikefan.profit.data.Food
import io.github.itsmikefan.profit.data.FoodLogEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Meal slots in day order (default for the spec's open question on slot names). */
val SLOTS = listOf("breakfast", "lunch", "preworkout", "dinner", "snack")

fun FoodLogEntry.macros() = Macros(kcal, protein, carbs, fat)
fun Food.per100() = Macros(kcal100, protein100, carbs100, fat100)
fun DailyTarget.macros() = Macros(kcal, protein, carbs, fat)

@OptIn(ExperimentalCoroutinesApi::class)
class EatViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = (app as ProFitApplication).db.food()
    val today: LocalDate = Program.gymDate(LocalDateTime.now())
    val date = MutableStateFlow(today)

    val log: StateFlow<List<FoodLogEntry>> = date.flatMapLatest { dao.log(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val target: StateFlow<DailyTarget?> = date.flatMapLatest { dao.targetOn(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Average kcal and protein over the 7 days ending on the viewed date (days with entries only). */
    val weekAverage: StateFlow<Macros?> = date.flatMapLatest { d ->
        dao.logBetween(d.minusDays(6), d).map { entries ->
            val days = entries.groupBy { it.date }
            if (days.isEmpty()) null
            else days.values.map { list -> list.fold(Macros.ZERO) { a, e -> a + e.macros() } }
                .reduce { a, b -> a + b } * (1.0 / days.size)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun shiftDay(days: Long) {
        date.value = date.value.plusDays(days)
    }

    fun add(food: Food, grams: Double, slot: String, day: LocalDate = date.value) = viewModelScope.launch {
        val m = Nutrition.forGrams(food.per100(), grams)
        dao.insertEntries(
            listOf(
                FoodLogEntry(
                    date = day, slot = slot, foodId = food.id, label = food.name, grams = grams,
                    kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                )
            )
        )
    }

    fun quickAdd(label: String, m: Macros, slot: String) = viewModelScope.launch {
        dao.insertEntries(
            listOf(FoodLogEntry(date = date.value, slot = slot, label = label, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat))
        )
    }

    /** New amount for a logged food: the snapshot is scaled, so later food edits never change it. */
    fun changeGrams(entry: FoodLogEntry, grams: Double) = viewModelScope.launch {
        val old = entry.grams ?: return@launch
        if (old <= 0) return@launch
        val m = entry.macros() * (grams / old)
        dao.updateEntry(entry.copy(grams = grams, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, updatedAt = System.currentTimeMillis()))
    }

    fun delete(entry: FoodLogEntry) = viewModelScope.launch { dao.deleteEntry(entry) }
    fun restore(entry: FoodLogEntry) = viewModelScope.launch { dao.insertEntries(listOf(entry)) }

    /** Copies the previous day's entries (optionally one slot) onto the viewed day. */
    fun copyPreviousDay(slot: String? = null) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val src = dao.logNow(date.value.minusDays(1)).filter { slot == null || it.slot == slot }
        dao.insertEntries(src.map { it.copy(id = java.util.UUID.randomUUID().toString(), date = date.value, loggedAt = now, createdAt = now, updatedAt = now) })
    }

    fun saveTarget(m: Macros) = viewModelScope.launch {
        dao.insertTarget(DailyTarget(effectiveFrom = today, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat))
    }
}
