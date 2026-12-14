package fr.daniel.mahjong.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StarsAndDailyTest {

    @Test
    fun starsRules() {
        val target = Stars.targetMs(144)
        assertEquals(0, Stars.of(won = false, aids = 0, elapsedMs = 1, tileCount = 144))
        assertEquals(3, Stars.of(won = true, aids = 0, elapsedMs = target, tileCount = 144))
        assertEquals(2, Stars.of(won = true, aids = 0, elapsedMs = target + 1, tileCount = 144))
        assertEquals(2, Stars.of(won = true, aids = 1, elapsedMs = target, tileCount = 144))
        assertEquals(1, Stars.of(won = true, aids = 2, elapsedMs = target + 1, tileCount = 144))
    }

    @Test
    fun dailyIsStableForADateAndChangesWithTheDate() {
        val ids = listOf("a", "b", "c", "d", "e")
        val day = LocalDate.of(2026, 12, 14)
        val first = Daily.config(day, GameMode.PAIRS, ids)
        assertEquals(first, Daily.config(day, GameMode.PAIRS, ids))
        assertEquals("2026-12-14", first.daily)
        assertEquals(Difficulty.NORMAL, first.difficulty)
        assertNotEquals(first.seed, Daily.config(day, GameMode.TRIPLE, ids).seed)
        assertNotEquals(first.seed, Daily.config(day.plusDays(1), GameMode.PAIRS, ids).seed)
        // Sur un mois, plusieurs plateaux différents sont tirés.
        val chosen = (0L until 30L).map { Daily.layoutId(day.plusDays(it), ids) }.toSet()
        assert(chosen.size > 1)
    }

    @Test
    fun dailyDealIsReproducible() {
        val layout = TestLayouts.big
        val config = Daily.config(LocalDate.of(2026, 1, 1), GameMode.PAIRS, listOf(layout.id))
        val a = Game.newGame(Board(layout), config).toSaved()
        val b = Game.newGame(Board(layout), config).toSaved()
        assertEquals(a.faces, b.faces)
    }

    @Test
    fun freeGameHasNoDailyKey() {
        val config = GameConfig("x", GameMode.PAIRS, Difficulty.NORMAL, true, false, 1)
        assertNull(config.daily)
    }
}
