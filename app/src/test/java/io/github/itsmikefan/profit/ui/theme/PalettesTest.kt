package io.github.itsmikefan.profit.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PalettesTest {
    @Test fun elevenCompletePalettes() {
        assertEquals(11, Palettes.size)
        assertEquals(11, Palettes.map { it.id }.toSet().size)
        Palettes.forEach { assertEquals(it.id, 8, it.map.size) }
        assertEquals(listOf("daylight"), Palettes.filter { it.isLight }.map { it.id })
    }

    /** The original 8 stay free; only the new ones are earned. */
    @Test fun onlyNewPalettesAreEarned() {
        assertTrue(Palettes.take(8).all { it.minLevel == 0 })
        assertEquals(listOf(10, 25, 40), Palettes.drop(8).map { it.minLevel })
    }

    @Test fun copiedFromSheet() {
        val midnight = Palettes.first()
        assertEquals(Color(0xFF0F1115), midnight.bgApp)
        assertEquals(Color(0xFF5C6577), midnight.map.last())
        assertEquals(Color(0xFFFF7070), Palettes.first { it.id == "high_contrast" }.danger)
    }

    @Test fun systemFollowsDarkMode() {
        assertEquals("midnight", resolvePalette(THEME_SYSTEM, systemDark = true).id)
        assertEquals("daylight", resolvePalette(THEME_SYSTEM, systemDark = false).id)
        assertEquals("daylight", resolvePalette(THEME_DYNAMIC, systemDark = false).id)
        assertEquals("lagoon", resolvePalette("lagoon", systemDark = false).id)
        assertEquals("midnight", resolvePalette("gone-in-a-later-version", systemDark = true).id)
    }

    /** Text and status colours stay readable (WCAG AA, 4.5:1) on cards in every palette. */
    @Test fun textMeetsAa() {
        Palettes.forEach { p ->
            listOf(p.textPrimary, p.textSecondary, p.confirmed, p.likely, p.caution, p.danger).forEach {
                assertTrue("${p.id} $it", contrast(it, p.bgSurface) >= 4.5f)
            }
            assertTrue(p.id, contrast(p.onAccent, p.accent) >= 4.5f)
        }
    }
}

class TokensTest {
    @Test fun musclesMapToCategories() {
        val p = Palettes.first()
        assertEquals(p.map[4], p.muscle("chest"))
        assertEquals(p.map[0], p.muscle("Lats"))
        assertEquals(p.map[7], p.muscle(null))
        assertEquals(p.map[7], p.muscle("something new"))
    }
}
