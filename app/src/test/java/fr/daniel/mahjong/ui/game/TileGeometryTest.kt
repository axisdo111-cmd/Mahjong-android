package fr.daniel.mahjong.ui.game

import fr.daniel.mahjong.engine.TilePos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TileGeometryTest {

    private val positions = listOf(TilePos(0, 0, 0), TilePos(2, 0, 0), TilePos(1, 0, 1))
    private val geometry = TileGeometry(positions, tileWidth = 100f, tileHeight = 130f, layerShift = 10f, thickness = 9f)

    @Test
    fun `face decalee selon la couche`() {
        assertEquals(WorldRect(100f, 0f, 200f, 130f), geometry.face(1))
        assertEquals(WorldRect(40f, -10f, 140f, 120f), geometry.face(2))
    }

    @Test
    fun `la couche du dessus est dessinee en dernier`() {
        assertEquals(listOf(0, 1, 2), geometry.drawOrder)
    }

    @Test
    fun `le toucher choisit la tuile la plus haute`() {
        assertEquals(2, geometry.hitTest(100f, 50f) { true })
        assertEquals(1, geometry.hitTest(100f, 50f) { it != 2 })
        assertEquals(0, geometry.hitTest(10f, 125f) { true })
        assertNull(geometry.hitTest(500f, 50f) { true })
    }

    @Test
    fun `rectangle englobant avec epaisseur`() {
        assertEquals(WorldRect(0f, -10f, 209f, 139f), geometry.bounds { true })
        assertNull(geometry.bounds { false })
    }
}
