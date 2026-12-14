package fr.daniel.mahjong.data

import fr.daniel.mahjong.engine.GameMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private fun win(ms: Long, stars: Int = 1, layout: String = "pagode", daily: String? = null) =
        GameResult(layout, GameMode.PAIRS, won = true, elapsedMs = ms, stars = stars, daily = daily)

    private val loss = GameResult("pagode", GameMode.PAIRS, won = false, elapsedMs = 5_000, stars = 0)

    @Test
    fun countsGamesWinsAndStreaks() {
        val stats = Stats().record(win(100_000)).record(win(80_000)).record(loss).record(win(90_000))
        val pairs = stats.mode(GameMode.PAIRS)
        assertEquals(4, pairs.played)
        assertEquals(3, pairs.won)
        assertEquals(75, pairs.winRate)
        assertEquals(1, pairs.currentStreak)
        assertEquals(2, pairs.bestStreak)
        assertEquals(90_000L, pairs.averageWinMs)
        assertEquals(0, stats.mode(GameMode.TRIPLE).played)
    }

    @Test
    fun keepsBestTimeAndStarsPerLayoutAndMode() {
        val stats = Stats().record(win(100_000, stars = 3)).record(win(80_000, stars = 1)).record(loss)
        val rec = stats.layout("pagode", GameMode.PAIRS)
        assertEquals(2, rec.wins)
        assertEquals(80_000L, rec.bestMs)
        assertEquals(3, rec.stars)
        assertEquals(0, stats.layout("pagode", GameMode.TRIPLE).wins)
    }

    @Test
    fun dailyWinsAndStreak() {
        val today = LocalDate.of(2026, 12, 14)
        var stats = Stats()
        for (d in listOf("2026-12-11", "2026-12-12", "2026-12-13")) stats = stats.record(win(1, daily = d))
        stats = stats.record(loss.copy(daily = "2026-12-14"))
        assertTrue(stats.dailyWon("2026-12-13", GameMode.PAIRS))
        assertFalse(stats.dailyWon("2026-12-14", GameMode.PAIRS))
        assertFalse(stats.dailyWon("2026-12-13", GameMode.TRIPLE))
        // Pas encore réussi aujourd'hui : la série court jusqu'à hier.
        assertEquals(3, stats.dailyStreak(today))
        assertEquals(0, stats.dailyStreak(today.plusDays(2)))
        assertEquals(3, stats.dailyCount(GameMode.PAIRS))
    }

    @Test
    fun jsonRoundTrip() {
        val stats = Stats().record(win(42_000, stars = 2, daily = "2026-12-14")).record(loss)
        val text = JsonFile.json.encodeToString(Stats.serializer(), stats)
        assertEquals(stats, JsonFile.json.decodeFromString(Stats.serializer(), text))
        val settings = GameSettings(mode = GameMode.TRIPLE, layoutId = "pagode", themeId = "ninja")
        assertEquals(
            settings,
            JsonFile.json.decodeFromString(GameSettings.serializer(), Json.encodeToString(GameSettings.serializer(), settings)),
        )
    }
}
