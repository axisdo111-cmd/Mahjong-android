package fr.daniel.mahjong.engine

/** Rectangle englobant en demi-unités (bornes max exclusives) et couche la plus haute. */
data class Bounds(val minX: Int, val minY: Int, val maxX: Int, val maxY: Int, val maxZ: Int) {
    val width: Int get() = maxX - minX
    val height: Int get() = maxY - minY
}

/**
 * Topologie d'un plateau : pour chaque tuile, celles qui la recouvrent et ses voisines
 * gauche/droite, calculées une seule fois.
 *
 * Une tuile est libre si aucune tuile présente ne la recouvre ET si son côté gauche
 * ou son côté droit est dégagé.
 */
class Board(val layout: Layout) {
    val positions: List<TilePos> = layout.positions
    val size: Int = positions.size

    private val coveredBy: Array<IntArray>
    private val leftNeighbors: Array<IntArray>
    private val rightNeighbors: Array<IntArray>

    init {
        val above = Array(size) { mutableListOf<Int>() }
        val left = Array(size) { mutableListOf<Int>() }
        val right = Array(size) { mutableListOf<Int>() }
        for (i in 0 until size) {
            val a = positions[i]
            for (j in 0 until size) {
                if (i == j) continue
                val b = positions[j]
                when {
                    b.z > a.z && a.overlaps(b) -> above[i] += j
                    b.z == a.z && kotlin.math.abs(b.y - a.y) < 2 && b.x == a.x - 2 -> left[i] += j
                    b.z == a.z && kotlin.math.abs(b.y - a.y) < 2 && b.x == a.x + 2 -> right[i] += j
                }
            }
        }
        coveredBy = Array(size) { above[it].toIntArray() }
        leftNeighbors = Array(size) { left[it].toIntArray() }
        rightNeighbors = Array(size) { right[it].toIntArray() }
    }

    /** [present] indique, pour chaque emplacement, si la tuile est encore sur le plateau. */
    fun isFree(index: Int, present: BooleanArray): Boolean {
        if (!present[index]) return false
        if (coveredBy[index].any { present[it] }) return false
        val leftBlocked = leftNeighbors[index].any { present[it] }
        val rightBlocked = rightNeighbors[index].any { present[it] }
        return !leftBlocked || !rightBlocked
    }

    fun freeTiles(present: BooleanArray): BooleanArray = BooleanArray(size) { isFree(it, present) }

    /** Rectangle englobant des tuiles présentes, ou null si le plateau est vide. */
    fun bounds(present: BooleanArray): Bounds? {
        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var maxY = Int.MIN_VALUE
        var maxZ = Int.MIN_VALUE
        for (i in 0 until size) {
            if (!present[i]) continue
            val p = positions[i]
            minX = minOf(minX, p.x)
            minY = minOf(minY, p.y)
            maxX = maxOf(maxX, p.x + 2)
            maxY = maxOf(maxY, p.y + 2)
            maxZ = maxOf(maxZ, p.z)
        }
        return if (maxZ == Int.MIN_VALUE) null else Bounds(minX, minY, maxX, maxY, maxZ)
    }
}
