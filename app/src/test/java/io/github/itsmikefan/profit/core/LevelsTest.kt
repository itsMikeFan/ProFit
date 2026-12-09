package io.github.itsmikefan.profit.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelsTest {
    @Test
    fun costRisesBy50AndCapsAt1500() {
        assertEquals(250, Levels.costOf(1))
        assertEquals(300, Levels.costOf(2))
        assertEquals(1500, Levels.costOf(26))
        assertEquals(1500, Levels.costOf(80))
    }

    @Test
    fun levelForMatchesTheDocTable() {
        assertEquals(1, Levels.levelFor(0))
        assertEquals(1, Levels.levelFor(249))
        assertEquals(2, Levels.levelFor(250))
        assertEquals(9, Levels.levelFor(4049))
        assertEquals(10, Levels.levelFor(4050))
        assertEquals(20, Levels.levelFor(13300))
        assertEquals(50, Levels.levelFor(57250))
        assertEquals(4050, Levels.totalFor(10))
    }

    @Test
    fun titlesRingsAndStarsChangeAtBandEdges() {
        assertEquals("rookie", Levels.titleFor(4))
        assertEquals("regular", Levels.titleFor(5))
        assertEquals("committed", Levels.titleFor(10))
        assertEquals("legend", Levels.titleFor(50))
        assertEquals(null, Levels.ringFor(4))
        assertEquals("bronze", Levels.ringFor(5))
        assertEquals("silver", Levels.ringFor(30))
        assertEquals("gold", Levels.ringFor(50))
        assertEquals(0, Levels.starsFor(59))
        assertEquals(2, Levels.starsFor(70))
    }

    @Test
    fun flameColoursFollowBestStreak() {
        assertEquals(listOf("orange"), Levels.flamesFor(11))
        assertEquals(listOf("orange", "blue", "violet"), Levels.flamesFor(26))
    }
}
