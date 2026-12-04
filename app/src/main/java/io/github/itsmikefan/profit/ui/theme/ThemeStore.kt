package io.github.itsmikefan.profit.ui.theme

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/**
 * The chosen theme id. SharedPreferences, not Room or DataStore, because it must be read
 * synchronously before the first frame to avoid a flash of the wrong colours.
 */
object ThemeStore {
    private const val FILE = "settings"
    private const val KEY = "theme"
    private var state: MutableState<String>? = null

    fun state(context: Context): MutableState<String> = state ?: mutableStateOf(
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: THEME_SYSTEM
    ).also { state = it }

    fun set(context: Context, id: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, id).apply()
        state(context).value = id
    }

    fun isKnown(id: String) = id == THEME_SYSTEM || id == THEME_DYNAMIC || Palettes.any { it.id == id }
}
