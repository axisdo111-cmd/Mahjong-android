package fr.daniel.mahjong.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Plateaux construits par programme pour les tests. */
object TestLayouts {

    /** Rectangle de [w] × [h] tuiles sur la couche [z], décalé de ([dx], [dy]) demi-unités. */
    fun rect(w: Int, h: Int, z: Int = 0, dx: Int = 0, dy: Int = 0): List<TilePos> =
        (0 until h).flatMap { j -> (0 until w).map { i -> TilePos(dx + 2 * i, dy + 2 * j, z) } }

    fun layout(id: String, positions: List<TilePos>) = Layout(id, id, positions)

    /** 120 tuiles : 8×8, 6×6, 4×4, 2×2 centrés. */
    val pyramid = layout(
        "pyramide",
        rect(8, 8) + rect(6, 6, 1, 2, 2) + rect(4, 4, 2, 4, 4) + rect(2, 2, 3, 6, 6),
    )

    /** 144 tuiles : 12×8 puis 8×6 centré. */
    val big = layout("grand", rect(12, 8) + rect(8, 6, 1, 4, 2))

    /** 3 piles de 4 tuiles collées sur la rangée [y]. */
    private fun towerRow(y: Int) = (0..3).flatMap { z -> listOf(TilePos(0, y, z), TilePos(2, y, z), TilePos(4, y, z)) }

    /** 24 tuiles : deux rangées de trois piles de 4 (difficile à distribuer). */
    val towers = layout("tours", towerRow(0) + towerRow(4))

    /** 12 tuiles, une seule rangée de piles : 2 tuiles libres au départ, injouable en mode triple. */
    val towersTripleImpossible = layout("tours-seules", towerRow(0))

    /** 36 tuiles avec décalages d'une demi-tuile. */
    val staggered = layout(
        "decale",
        rect(6, 3) + rect(6, 2, 0, 1, 6) + rect(3, 2, 1, 3, 1) + rect(2, 1, 2, 4, 2) + rect(1, 1, 3, 5, 2) +
            listOf(TilePos(20, 6, 0), TilePos(20, 8, 0), TilePos(20, 10, 0)),
    )

    /** [n] tuiles isolées (toutes libres en permanence). */
    fun spaced(n: Int) = layout("isolees", List(n) { TilePos(4 * it, 0, 0) })

    val all = listOf(pyramid, big, towers, staggered)

    /** Vérifie qu'une suite de groupes vide le plateau en respectant les règles. */
    fun assertValidSolution(
        board: Board,
        faces: IntArray,
        start: BooleanArray,
        solution: List<IntArray>,
    ) {
        val present = start.copyOf()
        for (group in solution) {
            group.forEach { assertTrue("Tuile $it pas libre", board.isFree(it, present)) }
            assertEquals(1, group.map { TileFaces.kind(faces[it]) }.distinct().size)
            group.forEach { present[it] = false }
        }
        assertTrue("Le plateau n'est pas vide", present.none { it })
    }
}
