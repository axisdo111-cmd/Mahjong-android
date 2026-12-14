package fr.daniel.mahjong.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutParserTest {

    @Test
    fun `lit nom, couches et positions`() {
        val text = """
            # Un petit plateau
            nom: Essai
            couche
            X.X.
            ....
            X.X.
            couche
            .X
        """.trimIndent()
        val layout = LayoutParser.parse("essai", text)
        assertEquals("Essai", layout.name)
        assertEquals(
            listOf(
                TilePos(0, 0, 0), TilePos(2, 0, 0), TilePos(0, 2, 0), TilePos(2, 2, 0),
                TilePos(1, 0, 1),
            ),
            layout.positions,
        )
    }

    @Test
    fun `nom par defaut = identifiant`() {
        assertEquals("abc", LayoutParser.parse("abc", "couche\nX").name)
    }

    @Test(expected = LayoutFormatException::class)
    fun `caractere inconnu refuse`() {
        LayoutParser.parse("x", "couche\nX.O")
    }

    @Test(expected = LayoutFormatException::class)
    fun `tuiles superposees refusees`() {
        LayoutParser.parse("x", "couche\nX\n.X")
    }

    @Test(expected = LayoutFormatException::class)
    fun `grille avant couche refusee`() {
        LayoutParser.parse("x", "X.X")
    }

    @Test(expected = LayoutFormatException::class)
    fun `plateau vide refuse`() {
        LayoutParser.parse("x", "couche\n....")
    }

    @Test
    fun `nombre de tuiles non multiple de 6 signale`() {
        val layout = LayoutParser.parse("x", "couche\nX.X.X.X")
        assertTrue(layout.problems().single().contains("multiple de 6"))
        assertTrue(TestLayouts.all.all { it.problems().isEmpty() })
    }
}
