package io.github.itsmikefan.profit.ui.theme

import androidx.compose.ui.graphics.Color

// The sheet's map.* colours reinterpreted as ProFit's categories (see the UI redesign doc).
val Palette.protein: Color get() = map[0] // map.video
val Palette.carbs: Color get() = map[5] // map.programs
val Palette.fat: Color get() = map[2] // map.audio

/** Colour for a muscle group, keyed by free-exercise-db muscle names. */
fun Palette.muscle(primaryMuscle: String?): Color = map[
    when (primaryMuscle?.lowercase()) {
        "lats", "middle back", "lower back", "traps" -> 0
        "hamstrings", "calves" -> 1
        "shoulders", "neck" -> 2
        "biceps", "triceps", "forearms" -> 3
        "chest" -> 4
        "quadriceps", "glutes", "abductors", "adductors" -> 5
        "abdominals" -> 6
        else -> 7
    }
]
