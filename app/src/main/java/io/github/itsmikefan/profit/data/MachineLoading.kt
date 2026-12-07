package io.github.itsmikefan.profit.data

/**
 * Machines come pin-loaded (weight stack) or plate-loaded, and their kg don't compare: JOHNNY's pin chest press
 * PR is ~50 kg, the plate-loaded one ~100 kg. A machine stays one exercise; each set records its loading.
 */
object MachineLoading {
    const val PIN = "pin"
    const val PLATE = "plate"

    /** Machines that are usually plate-loaded; every other machine starts as pin-loaded. */
    val PLATE_FIRST = setOf(
        "chest_supported_row", "leg_press", "hack_squat", "high_row_machine", "low_row_machine", "machine_lat_pulldown",
        "pendulum_squat", "belt_squat", "v_squat", "leg_press_calf_raise", "shrug_machine",
    ).map { "builtin:$it" }.toSet()

    /** Separate plate-loaded copies from older versions, and the machine they now are a loading of. */
    val MERGED = mapOf(
        "plate_loaded_chest_press" to "machine_chest_press",
        "plate_loaded_incline_press" to "incline_machine_press",
        "plate_loaded_row" to "machine_row",
        "plate_loaded_shoulder_press" to "machine_shoulder_press",
    ).entries.associate { (from, to) -> "builtin:$from" to "builtin:$to" }

    /** Smith machines always take plates and bodyweight machines have none, so no choice there. */
    fun applies(e: Exercise) = e.equipment == "machine" && !e.isBodyweight && !e.id.startsWith("builtin:smith_")

    fun default(e: Exercise): String? = if (!applies(e)) null else if (e.id in PLATE_FIRST) PLATE else PIN

    /** A card with no pick uses what was done last time on this machine, else the machine's default. */
    fun cardDefault(e: Exercise, lastUsed: String?): String? = if (!applies(e)) null else lastUsed ?: default(e)
}
