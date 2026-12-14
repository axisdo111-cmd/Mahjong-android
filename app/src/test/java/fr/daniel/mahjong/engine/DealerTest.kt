package fr.daniel.mahjong.engine

import fr.daniel.mahjong.engine.TestLayouts.assertValidSolution
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DealerTest {

    @Test
    fun `144 tuiles en mode paires = jeu traditionnel complet`() {
        val units = Dealer.buildUnits(144, GameMode.PAIRS, Random(1))
        val counts = units.flatMap { it.toList() }.groupingBy { it }.eachCount()
        (0 until 34).forEach { assertEquals("face $it", 4, counts[it]) }
        (34 until 42).forEach { assertEquals("face $it", 1, counts[it]) }
    }

    @Test
    fun `chaque groupe contient des faces de meme sorte`() {
        for (mode in GameMode.entries) {
            Dealer.buildUnits(72, mode, Random(2)).forEach { unit ->
                assertEquals(mode.groupSize, unit.size)
                assertEquals(1, unit.map { TileFaces.kind(it) }.distinct().size)
            }
        }
    }

    @Test
    fun `toute distribution est gagnable`() {
        for (layout in TestLayouts.all) {
            val board = Board(layout)
            for (mode in GameMode.entries) {
                for (seed in 0L until 30L) {
                    val deal = Dealer.deal(board, mode, Random(seed))
                    assertValidSolution(board, deal.faces, BooleanArray(board.size) { true }, deal.solution)
                }
            }
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `plateau avec moins de 3 tuiles libres refuse en mode triple`() {
        val board = Board(TestLayouts.towersTripleImpossible)
        Dealer.deal(board, GameMode.PAIRS, Random(0)) // jouable en paires
        Dealer.deal(board, GameMode.TRIPLE, Random(0))
    }

    @Test
    fun `meme graine, meme distribution`() {
        val board = Board(TestLayouts.pyramid)
        val a = Dealer.deal(board, GameMode.PAIRS, Random(42))
        val b = Dealer.deal(board, GameMode.PAIRS, Random(42))
        assertArrayEquals(a.faces, b.faces)
    }

    @Test
    fun `remelange en mode paires garde les faces et reste gagnable`() {
        val board = Board(TestLayouts.big)
        val deal = Dealer.deal(board, GameMode.PAIRS, Random(3))
        val present = BooleanArray(board.size) { true }
        deal.solution.take(20).forEach { g -> g.forEach { present[it] = false } }

        val result = Dealer.reshuffle(board, deal.faces, present, GameMode.PAIRS, emptyList(), 0, Random(9))

        assertTrue(result.guaranteed)
        val before = (0 until board.size).filter { present[it] }.map { deal.faces[it] }.sorted()
        val after = (0 until board.size).filter { present[it] }.map { result.faces[it] }.sorted()
        assertEquals(before, after)
        (0 until board.size).filter { !present[it] }.forEach { assertEquals(deal.faces[it], result.faces[it]) }
        assertValidSolution(board, result.faces, present, result.solution!!)
    }

    @Test
    fun `remelange en mode triple complete d'abord la barre`() {
        val board = Board(TestLayouts.pyramid)
        val deal = Dealer.deal(board, GameMode.TRIPLE, Random(5))
        val present = BooleanArray(board.size) { true }
        // On a pris 2 tuiles de groupes différents : elles sont dans la barre.
        val inBar = listOf(deal.solution[0][0], deal.solution[1][0])
        inBar.forEach { present[it] = false }
        val barFaces = inBar.map { deal.faces[it] }

        val result = Dealer.reshuffle(board, deal.faces, present, GameMode.TRIPLE, barFaces, 7, Random(1))

        assertTrue(result.guaranteed)
        val solution = result.solution!!
        // Les deux premiers groupes (2 tuiles chacun) complètent les sortes de la barre.
        val firstKinds = solution.take(2).map { g ->
            assertEquals(2, g.size)
            TileFaces.kind(result.faces[g[0]])
        }.toSet()
        assertEquals(barFaces.map { TileFaces.kind(it) }.toSet(), firstKinds)
        assertValidSolution(board, result.faces, present, solution)
    }
}
