package fr.daniel.mahjong.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardTest {

    private fun board(vararg positions: TilePos) = Board(Layout("t", "t", positions.toList()))
    private fun all(board: Board) = BooleanArray(board.size) { true }

    @Test
    fun `dans une rangee seules les extremites sont libres`() {
        val b = board(TilePos(0, 0, 0), TilePos(2, 0, 0), TilePos(4, 0, 0))
        assertArrayEquals(booleanArrayOf(true, false, true), b.freeTiles(all(b)))
    }

    @Test
    fun `la tuile du milieu se libere quand un cote se vide`() {
        val b = board(TilePos(0, 0, 0), TilePos(2, 0, 0), TilePos(4, 0, 0))
        assertTrue(b.isFree(1, booleanArrayOf(false, true, true)))
    }

    @Test
    fun `une tuile recouverte est bloquee`() {
        val b = board(TilePos(0, 0, 0), TilePos(0, 0, 1))
        assertFalse(b.isFree(0, all(b)))
        assertTrue(b.isFree(1, all(b)))
        assertTrue(b.isFree(0, booleanArrayOf(true, false)))
    }

    @Test
    fun `une tuile decalee d'une demi-case recouvre ses voisines du dessous`() {
        val b = board(TilePos(0, 0, 0), TilePos(2, 2, 0), TilePos(1, 1, 1))
        assertFalse(b.isFree(0, all(b)))
        assertFalse(b.isFree(1, all(b)))
        assertTrue(b.isFree(2, all(b)))
    }

    @Test
    fun `une voisine decalee d'une demi-hauteur bloque le cote`() {
        // Tuile 1 au milieu, voisine gauche décalée de 1 en hauteur, voisine droite alignée.
        val b = board(TilePos(0, 1, 0), TilePos(2, 0, 0), TilePos(4, 0, 0))
        assertFalse(b.isFree(1, all(b)))
    }

    @Test
    fun `une tuile absente n'est pas libre`() {
        val b = board(TilePos(0, 0, 0))
        assertFalse(b.isFree(0, booleanArrayOf(false)))
    }

    @Test
    fun `rectangle englobant des tuiles restantes`() {
        val b = board(TilePos(0, 0, 0), TilePos(2, 0, 0), TilePos(1, 4, 2))
        assertEquals(Bounds(0, 0, 4, 6, 2), b.bounds(all(b)))
        assertEquals(Bounds(1, 4, 3, 6, 2), b.bounds(booleanArrayOf(false, false, true)))
        assertNull(b.bounds(BooleanArray(3)))
    }
}
