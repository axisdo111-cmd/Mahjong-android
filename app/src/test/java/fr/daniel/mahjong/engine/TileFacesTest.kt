package fr.daniel.mahjong.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileFacesTest {

    @Test
    fun `42 faces et 36 sortes`() {
        val faces = 0 until TileFaces.FACE_COUNT
        assertEquals(42, faces.count())
        assertEquals(36, faces.map { TileFaces.kind(it) }.distinct().size)
    }

    @Test
    fun `suite et rang aller-retour`() {
        for (face in 0 until TileFaces.FACE_COUNT) {
            assertEquals(face, TileFaces.face(TileFaces.suit(face), TileFaces.rank(face)))
        }
        assertEquals(0, TileFaces.face(Suit.DOTS, 1))
        assertEquals(41, TileFaces.face(Suit.SEASON, 4))
    }

    @Test
    fun `fleurs entre elles, saisons entre elles`() {
        val flower1 = TileFaces.face(Suit.FLOWER, 1)
        val flower3 = TileFaces.face(Suit.FLOWER, 3)
        val season1 = TileFaces.face(Suit.SEASON, 1)
        assertTrue(TileFaces.matches(flower1, flower3))
        assertFalse(TileFaces.matches(flower1, season1))
        assertFalse(TileFaces.matches(TileFaces.face(Suit.DOTS, 1), TileFaces.face(Suit.DOTS, 2)))
    }
}
