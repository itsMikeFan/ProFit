package io.github.itsmikefan.profit.core

/** Level maths and the milestone table. Pure, unit-tested (LevelsTest). */
object Levels {
    /** XP to go from [level] to the next: 250, 300, 350 … capped at 1,500 from level 26 on. */
    fun costOf(level: Int): Int = minOf(250 + 50 * (level - 1), 1500)

    /** Total XP needed to reach [level] (level 1 = 0). */
    fun totalFor(level: Int): Int = (1 until level).sumOf { costOf(it) }

    fun levelFor(xp: Int): Int {
        var level = 1
        var left = xp
        while (left >= costOf(level)) { left -= costOf(level); level++ }
        return level
    }

    /** Title ids, matched to strings in the UI. */
    fun titleFor(level: Int): String = when {
        level >= 50 -> "legend"
        level >= 40 -> "iron"
        level >= 30 -> "veteran"
        level >= 20 -> "dedicated"
        level >= 10 -> "committed"
        level >= 5 -> "regular"
        else -> "rookie"
    }

    /** Ring around the level number. */
    fun ringFor(level: Int): String? = when {
        level >= 50 -> "gold"
        level >= 30 -> "silver"
        level >= 5 -> "bronze"
        else -> null
    }

    /** Stars on the gold ring: one per 10 levels after 50. */
    fun starsFor(level: Int): Int = if (level < 60) 0 else (level - 50) / 10

    /** Level milestones, ids matched to strings in the UI. */
    val rewards: List<Pair<Int, String>> = listOf(
        5 to "ring_bronze",
        10 to "theme_ember",
        15 to "icon_ember",
        20 to "trophy_iron",
        25 to "theme_aurora",
        30 to "trophy_silver",
        40 to "theme_obsidian_gold",
        50 to "trophy_gold",
    )

    /** Flame colours by best streak in weeks. */
    val flames: List<Pair<Int, String>> = listOf(0 to "orange", 12 to "blue", 26 to "violet", 52 to "white_gold")

    fun flamesFor(bestStreakWeeks: Int): List<String> = flames.filter { bestStreakWeeks >= it.first }.map { it.second }
}
