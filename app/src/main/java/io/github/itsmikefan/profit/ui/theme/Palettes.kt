package io.github.itsmikefan.profit.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * One theme from the palette sheet. Field names follow the sheet's tokens
 * (bg.app, bg.surface, bg.raised, border.subtle, text.*, accent, accent.on, status.*, map.*).
 */
data class Palette(
    val id: String,
    val name: String,
    val isLight: Boolean,
    val bgApp: Color,
    val bgSurface: Color,
    val bgRaised: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val confirmed: Color,
    val likely: Color,
    val caution: Color,
    val danger: Color,
    /** The sheet's map.* in order: video, images, audio, documents, archives, programs, system, other. */
    val map: List<Color>,
    /** Earned at this level (levels and streaks); 0 for the original palettes, which are always free. */
    val minLevel: Int = 0,
)

private fun palette(id: String, name: String, isLight: Boolean, vararg hex: Long, minLevel: Int = 0): Palette {
    val c = hex.map { Color(it) }
    return Palette(id, name, isLight, c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], c[9], c[10], c[11], c.drop(12), minLevel)
}

/** Sheet order. Hex values copied exactly from the palette sheet. */
val Palettes: List<Palette> = listOf(
    palette(
        "midnight", "Midnight", false,
        0xFF0F1115, 0xFF171A21, 0xFF1F232C, 0xFF2A2F3A,
        0xFFE6E8EE, 0xFF9AA3B2, 0xFF7B8CFF, 0xFF0B0D12,
        0xFF3FB97F, 0xFF5AA9FF, 0xFFE5A84B, 0xFFF06A6A,
        0xFF5B8DEF, 0xFF3FB9A0, 0xFFC77DDB, 0xFFE5A84B, 0xFFE0736A, 0xFF9DB55A, 0xFF8A93A6, 0xFF5C6577,
    ),
    palette(
        "daylight", "Daylight", true,
        0xFFF6F7F9, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE2E5EA,
        0xFF161A22, 0xFF5B6473, 0xFF3D5AFE, 0xFFFFFFFF,
        0xFF1A7F4B, 0xFF0B5CAD, 0xFF8A5A00, 0xFFC62828,
        0xFF3D6FD6, 0xFF1F9A82, 0xFFA255BC, 0xFFC98A1E, 0xFFC9504A, 0xFF6E8C2C, 0xFF7A8394, 0xFFA3ABB8,
    ),
    palette(
        "graphite", "Graphite", false,
        0xFF000000, 0xFF0A0A0A, 0xFF141414, 0xFF262626,
        0xFFEDEDED, 0xFFA3A3A3, 0xFF2DD4AA, 0xFF00140F,
        0xFF4ADE80, 0xFF60A5FA, 0xFFFBBF24, 0xFFF87171,
        0xFF5B8DEF, 0xFF3FB9A0, 0xFFC77DDB, 0xFFE5A84B, 0xFFE0736A, 0xFF9DB55A, 0xFF8A93A6, 0xFF5C6577,
    ),
    palette(
        "nord_frost", "Nord Frost", false,
        0xFF2E3440, 0xFF3B4252, 0xFF434C5E, 0xFF4C566A,
        0xFFECEFF4, 0xFFD8DEE9, 0xFF88C0D0, 0xFF2E3440,
        0xFFA3BE8C, 0xFF8FBCBB, 0xFFEBCB8B, 0xFFEE9BA2,
        0xFF5B8DEF, 0xFF3FB9A0, 0xFFC77DDB, 0xFFE5A84B, 0xFFE0736A, 0xFF9DB55A, 0xFF8A93A6, 0xFF5C6577,
    ),
    palette(
        "espresso", "Espresso", false,
        0xFF17120F, 0xFF201914, 0xFF2B221B, 0xFF3A2E25,
        0xFFF1E6D8, 0xFFB9A592, 0xFFD9A066, 0xFF1A120B,
        0xFF9DBE7C, 0xFF8FB6CF, 0xFFE6B35C, 0xFFE5806C,
        0xFF7C9BBF, 0xFF86B59A, 0xFFB58FB0, 0xFFDDAE6A, 0xFFD07C5F, 0xFFA9B86C, 0xFF9A8878, 0xFF5E4E42,
    ),
    palette(
        "lofi_dusk", "Lo-fi Dusk", false,
        0xFF191829, 0xFF201F33, 0xFF29283F, 0xFF353352,
        0xFFECE8F7, 0xFFA8A3C6, 0xFFF4AFA3, 0xFF1E1B2E,
        0xFF8ED6B9, 0xFF8DB6F5, 0xFFF3CB8D, 0xFFF28C9E,
        0xFF7F9DF0, 0xFF6FCBB5, 0xFFC59DF0, 0xFFF2C98D, 0xFFEF8E9E, 0xFFA9D49A, 0xFF9592B9, 0xFF57547C,
    ),
    palette(
        "lagoon", "Lagoon", false,
        0xFF0E1B1F, 0xFF132429, 0xFF1A2E34, 0xFF24404A,
        0xFFE3F1F0, 0xFF93B3B3, 0xFF5FD3C6, 0xFF0B1A1C,
        0xFF7DD3A0, 0xFF7FB8E8, 0xFFEAC27A, 0xFFEE8A8A,
        0xFF6E9FE0, 0xFF4FC2B0, 0xFFA98FE0, 0xFFE5BE79, 0xFFE08876, 0xFF9FCB7E, 0xFF7F9EA3, 0xFF3F5F66,
    ),
    palette(
        "high_contrast", "High Contrast", false,
        0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF,
        0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFF00, 0xFF000000,
        0xFF00FF7F, 0xFF00FFFF, 0xFFFFFF00, 0xFFFF7070,
        0xFF5B8DEF, 0xFF3FB9A0, 0xFFC77DDB, 0xFFE5A84B, 0xFFE0736A, 0xFF9DB55A, 0xFF8A93A6, 0xFF5C6577,
    ),
    // Earned themes (levels 10, 25, 40). Not on the original sheet; same tokens, AA-checked in PalettesTest.
    palette(
        "ember", "Ember", false,
        0xFF14100E, 0xFF1C1613, 0xFF261D18, 0xFF3A2C24,
        0xFFF3E9E2, 0xFFB8A79B, 0xFFFF7A1A, 0xFF1A0D04,
        0xFF7FCB8A, 0xFF7FB4E8, 0xFFF2C14E, 0xFFF0706A,
        0xFF7C9BBF, 0xFF86B59A, 0xFFB58FB0, 0xFFDDAE6A, 0xFFD07C5F, 0xFFA9B86C, 0xFF9A8878, 0xFF5E4E42,
        minLevel = 10,
    ),
    palette(
        "aurora", "Aurora", false,
        0xFF0B1020, 0xFF111833, 0xFF18213F, 0xFF263157,
        0xFFE6ECFF, 0xFF98A3C7, 0xFF5EF2B0, 0xFF04140D,
        0xFF6FE3A1, 0xFF7AB8FF, 0xFFF5C76B, 0xFFFF7C8A,
        0xFF7F9DF0, 0xFF4FD1B5, 0xFFB794F6, 0xFFF2C98D, 0xFFEF8E9E, 0xFFA9D49A, 0xFF8E98C0, 0xFF4A5480,
        minLevel = 25,
    ),
    palette(
        "obsidian_gold", "Obsidian Gold", false,
        0xFF0A0A0B, 0xFF121214, 0xFF1A1A1D, 0xFF2C2A24,
        0xFFF2EFE6, 0xFFA9A396, 0xFFE2B84A, 0xFF1A1405,
        0xFF7BC98F, 0xFF7FB0E0, 0xFFE2B84A, 0xFFE5776F,
        0xFF5B8DEF, 0xFF3FB9A0, 0xFFC77DDB, 0xFFE5A84B, 0xFFE0736A, 0xFF9DB55A, 0xFF8A93A6, 0xFF5C6577,
        minLevel = 40,
    ),
)

/** Saved theme ids besides the palette ids. */
const val THEME_SYSTEM = "system"
const val THEME_DYNAMIC = "dynamic"

/** The palette to draw with. "system" and "dynamic" follow dark mode with Daylight/Midnight. */
fun resolvePalette(id: String, systemDark: Boolean): Palette =
    Palettes.firstOrNull { it.id == id }
        ?: Palettes.first { it.id == if (systemDark) "midnight" else "daylight" }
