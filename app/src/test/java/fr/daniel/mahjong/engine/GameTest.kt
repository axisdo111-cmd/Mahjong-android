package fr.daniel.mahjong.engine

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {

    private fun config(
        layout: Layout,
        mode: GameMode = GameMode.PAIRS,
        difficulty: Difficulty = Difficulty.NORMAL,
        timeLimit: Boolean = false,
        seed: Long = 7,
    ) = GameConfig(layout.id, mode, difficulty, showChrono = true, timeLimit = timeLimit, seed = seed)

    private fun newGame(layout: Layout, mode: GameMode = GameMode.PAIRS, difficulty: Difficulty = Difficulty.NORMAL) =
        Game.newGame(Board(layout), config(layout, mode, difficulty))

    /** Partie construite à la main : faces imposées, toutes les tuiles présentes. */
    private fun customGame(layout: Layout, faces: List<Int>, mode: GameMode, difficulty: Difficulty): Game {
        val saved = SavedGame(
            config(layout, mode, difficulty), faces, List(faces.size) { true }, emptyList(),
            0, 0, 0, 0, GameStatus.PLAYING,
        )
        return Game.restore(Board(layout), saved)
    }

    private fun solutionOf(game: Game) =
        Dealer.deal(game.board, game.mode, Random(game.config.seed)).solution

    @Test
    fun `mode paires - rejouer la solution gagne la partie`() {
        val game = newGame(TestLayouts.pyramid)
        for (group in solutionOf(game)) {
            assertEquals(TapResult.Selected(group[0]), game.tap(group[0]))
            assertEquals(TapResult.Matched(group[0], group[1]), game.tap(group[1]))
        }
        assertEquals(GameStatus.WON, game.status)
        assertEquals(0, game.remainingTiles)
    }

    @Test
    fun `mode paires - selection, deselection, tuile bloquee`() {
        val game = newGame(TestLayouts.towers)
        val blocked = (0 until game.board.size).first { !game.isFree(it) }
        assertEquals(TapResult.Ignored, game.tap(blocked))

        val free = (0 until game.board.size).first { game.isFree(it) }
        assertEquals(TapResult.Selected(free), game.tap(free))
        assertEquals(TapResult.Deselected, game.tap(free))
        assertNull(game.selected)
    }

    @Test
    fun `mode paires - deux faces differentes changent la selection`() {
        val game = customGame(TestLayouts.spaced(6), listOf(0, 1, 0, 1, 2, 2), GameMode.PAIRS, Difficulty.NORMAL)
        game.tap(0)
        assertEquals(TapResult.Selected(1), game.tap(1))
        assertEquals(TapResult.Matched(1, 3), game.tap(3))
    }

    @Test
    fun `mode triple - rejouer la solution gagne la partie`() {
        for (difficulty in Difficulty.entries) {
            val game = newGame(TestLayouts.big, GameMode.TRIPLE, difficulty)
            for (group in solutionOf(game)) {
                group.forEachIndexed { n, tile ->
                    val result = game.tap(tile) as TapResult.MovedToBar
                    assertEquals(if (n == 2) 3 else 0, result.cleared.size)
                }
                assertTrue(game.bar.isEmpty())
            }
            assertEquals(GameStatus.WON, game.status)
        }
    }

    @Test
    fun `mode triple - les tuiles identiques se rangent cote a cote dans la barre`() {
        val game = customGame(TestLayouts.spaced(6), listOf(0, 1, 0, 1, 0, 1), GameMode.TRIPLE, Difficulty.NORMAL)
        game.tap(0)
        game.tap(1)
        game.tap(2)
        assertEquals(listOf(0, 2, 1), game.bar)
    }

    @Test
    fun `mode triple - barre pleine = defaite, annuler redonne une chance`() {
        val faces = List(12) { it % 4 } // 4 sortes, 3 tuiles chacune
        val expert = customGame(TestLayouts.spaced(12), faces, GameMode.TRIPLE, Difficulty.EXPERT)
        (0..4).forEach { expert.tap(it) }
        assertEquals(GameStatus.LOST_BAR_FULL, expert.status)
        assertFalse(expert.canUndo) // Expert : aucune annulation

        val easy = customGame(TestLayouts.spaced(12), faces, GameMode.TRIPLE, Difficulty.DIFFICILE)
        (0..5).forEach { easy.tap(it) }
        assertEquals(GameStatus.LOST_BAR_FULL, easy.status)
        assertTrue(easy.undo())
        assertEquals(GameStatus.PLAYING, easy.status)
        assertEquals(5, easy.bar.size)
        assertFalse(easy.canUndo) // Difficile : une seule annulation
    }

    @Test
    fun `annuler remet les tuiles`() {
        val game = newGame(TestLayouts.pyramid)
        val group = solutionOf(game).first()
        game.tap(group[0])
        game.tap(group[1])
        assertEquals(118, game.remainingTiles)
        assertTrue(game.undo())
        assertEquals(120, game.remainingTiles)
        assertFalse(game.undo()) // plus d'historique
    }

    @Test
    fun `indice donne une paire jouable et se decompte`() {
        val game = newGame(TestLayouts.pyramid, difficulty = Difficulty.DIFFICILE)
        val hint = game.hint()!!
        assertEquals(2, hint.size)
        assertTrue(hint.all { game.isFree(it) })
        assertTrue(TileFaces.matches(game.faceAt(hint[0]), game.faceAt(hint[1])))
        assertEquals(0, game.hintsLeft)
        assertNull(game.hint())
    }

    @Test
    fun `indice en mode triple complete la barre`() {
        val game = customGame(TestLayouts.spaced(6), listOf(0, 1, 0, 1, 0, 1), GameMode.TRIPLE, Difficulty.NORMAL)
        game.tap(1)
        assertEquals(listOf(3, 5), game.hint())
    }

    @Test
    fun `plus de coup - remelange possible puis defaite sans remelange`() {
        // Rangée de 4 : seules les extrémités sont libres, et elles diffèrent.
        val row = TestLayouts.layout("rangee", TestLayouts.rect(4, 1) + TestLayouts.rect(2, 1, 0, 0, 4))
        val faces = listOf(0, 1, 0, 1, 2, 2)
        val game = customGame(row, faces, GameMode.PAIRS, Difficulty.NORMAL)
        game.tap(4)
        game.tap(5)
        assertTrue(game.noMovesAvailable)
        assertTrue(game.canShuffle)
        assertTrue(game.shuffle())
        assertFalse(game.noMovesAvailable)
        assertEquals(2, game.shufflesLeft)

        val expert = customGame(row, faces, GameMode.PAIRS, Difficulty.EXPERT)
        expert.tap(4)
        expert.tap(5)
        assertEquals(GameStatus.LOST_NO_MOVES, expert.status)
    }

    @Test
    fun `temps limite`() {
        val layout = TestLayouts.pyramid
        val game = Game.newGame(Board(layout), config(layout, timeLimit = true))
        val limit = game.timeLimitMs!!
        assertEquals(120 * 6_000L, limit)
        game.tick(limit - 1)
        assertEquals(GameStatus.PLAYING, game.status)
        game.tick(1)
        assertEquals(GameStatus.LOST_TIME, game.status)
        game.tick(1000)
        assertEquals(limit, game.elapsedMs) // le temps s'arrête une fois la partie finie
    }

    @Test
    fun `sauvegarde et reprise en JSON`() {
        val game = newGame(TestLayouts.big, GameMode.TRIPLE)
        solutionOf(game).take(5).flatMap { it.toList() }.plus(solutionOf(game)[5][0]).forEach { game.tap(it) }
        game.tick(12_345)

        val json = Json.encodeToString(SavedGame.serializer(), game.toSaved())
        val restored = Game.restore(Board(TestLayouts.big), Json.decodeFromString(SavedGame.serializer(), json))

        assertEquals(game.toSaved(), restored.toSaved())
        assertEquals(1, restored.bar.size)
        assertEquals(12_345, restored.elapsedMs)
    }
}
