package io.github.itsmikefan.profit.data

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * The few game choices the user makes, plus what was already shown. XP itself is never stored:
 * it is computed from the workouts (core/Game.kt). [highestLevel] and [bestStreakWeeks] only grow,
 * so rewards stay earned even if a deleted workout lowers the level.
 */
data class GameSettings(
    val enabled: Boolean = true,
    /** Mondays of paused weeks. */
    val pauses: Set<LocalDate> = emptySet(),
    val highestLevel: Int = 1,
    val celebratedLevel: Int = 1,
    val bestStreakWeeks: Int = 0,
    /** XP already shown, so the next sheet shows only what is new. */
    val shownXp: Int = 0,
    val seenBadges: Set<String> = emptySet(),
    val flame: String = "orange",
    val appIcon: String = "default",
    val introShown: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("pauses", JSONArray(pauses.sorted().map { it.toString() }))
        .put("highestLevel", highestLevel)
        .put("celebratedLevel", celebratedLevel)
        .put("bestStreakWeeks", bestStreakWeeks)
        .put("shownXp", shownXp)
        .put("seenBadges", JSONArray(seenBadges.sorted()))
        .put("flame", flame)
        .put("appIcon", appIcon)
        .put("introShown", introShown)

    /** A backup merged into this install: union of pauses and seen badges, the higher of every counter. */
    fun merge(other: GameSettings) = copy(
        pauses = pauses + other.pauses,
        highestLevel = maxOf(highestLevel, other.highestLevel),
        celebratedLevel = maxOf(celebratedLevel, other.celebratedLevel),
        bestStreakWeeks = maxOf(bestStreakWeeks, other.bestStreakWeeks),
        shownXp = maxOf(shownXp, other.shownXp),
        seenBadges = seenBadges + other.seenBadges,
        introShown = introShown || other.introShown,
    )

    companion object {
        /** Unknown or broken fields fall back to the defaults. */
        fun fromJson(json: JSONObject?): GameSettings {
            if (json == null) return GameSettings()
            val d = GameSettings()
            fun strings(key: String) = json.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            return GameSettings(
                enabled = json.optBoolean("enabled", d.enabled),
                pauses = strings("pauses").mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet(),
                highestLevel = json.optInt("highestLevel", d.highestLevel),
                celebratedLevel = json.optInt("celebratedLevel", d.celebratedLevel),
                bestStreakWeeks = json.optInt("bestStreakWeeks", d.bestStreakWeeks),
                shownXp = json.optInt("shownXp", d.shownXp),
                seenBadges = strings("seenBadges").toSet(),
                flame = json.optString("flame", d.flame),
                appIcon = json.optString("appIcon", d.appIcon),
                introShown = json.optBoolean("introShown", d.introShown),
            )
        }
    }
}

/** SharedPreferences, like the theme: small, read synchronously, and part of the JSON backup's settings. */
object GameStore {
    private const val FILE = "settings"
    private const val KEY = "game"
    private var state: MutableState<GameSettings>? = null

    fun state(context: Context): MutableState<GameSettings> = state ?: mutableStateOf(
        GameSettings.fromJson(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)?.let { runCatching { JSONObject(it) }.getOrNull() })
    ).also { state = it }

    fun update(context: Context, change: (GameSettings) -> GameSettings) {
        val s = state(context)
        val next = change(s.value)
        if (next == s.value) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, next.toJson().toString()).apply()
        s.value = next
    }
}
