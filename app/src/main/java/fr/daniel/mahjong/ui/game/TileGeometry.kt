package fr.daniel.mahjong.ui.game

import fr.daniel.mahjong.engine.TilePos

/** Rectangle simple en coordonnées « monde » (indépendant de l'écran). */
data class WorldRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
}

/**
 * Géométrie du plateau en coordonnées « monde » : une tuile mesure [tileWidth] × [tileHeight],
 * chaque couche est décalée de [layerShift] vers le haut-gauche, et l'épaisseur [thickness]
 * de la tuile est visible en bas à droite.
 */
class TileGeometry(
    private val positions: List<TilePos>,
    val tileWidth: Float = 100f,
    val tileHeight: Float = 130f,
    val layerShift: Float = 10f,
    val thickness: Float = 9f,
) {
    /** Ordre de dessin : couches de bas en haut, puis en diagonale du haut-gauche vers le bas-droite. */
    val drawOrder: List<Int> = positions.indices.sortedWith(
        compareBy({ positions[it].z }, { positions[it].x + positions[it].y }, { positions[it].x }),
    )

    /** Rectangle de la face visible de la tuile [index]. */
    fun face(index: Int): WorldRect {
        val p = positions[index]
        val left = p.x * tileWidth / 2 - p.z * layerShift
        val top = p.y * tileHeight / 2 - p.z * layerShift
        return WorldRect(left, top, left + tileWidth, top + tileHeight)
    }

    /** Rectangle de la tuile avec son épaisseur. */
    fun body(index: Int): WorldRect {
        val f = face(index)
        return WorldRect(f.left, f.top, f.right + thickness, f.bottom + thickness)
    }

    /** Rectangle englobant les tuiles présentes, ou null s'il n'y en a aucune. */
    fun bounds(present: (Int) -> Boolean): WorldRect? {
        var result: WorldRect? = null
        for (i in positions.indices) {
            if (!present(i)) continue
            val b = body(i)
            result = result?.let {
                WorldRect(minOf(it.left, b.left), minOf(it.top, b.top), maxOf(it.right, b.right), maxOf(it.bottom, b.bottom))
            } ?: b
        }
        return result
    }

    /** Tuile présente la plus haute sous le point (x, y), ou null. */
    fun hitTest(x: Float, y: Float, present: (Int) -> Boolean): Int? =
        drawOrder.lastOrNull { present(it) && face(it).contains(x, y) }
}
