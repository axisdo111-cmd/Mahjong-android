package fr.daniel.mahjong.engine

import kotlin.math.abs

/**
 * Position d'une tuile en demi-unités : une tuile occupe 2 × 2 demi-cases à partir de (x, y),
 * sur la couche z (0 = couche du bas).
 */
data class TilePos(val x: Int, val y: Int, val z: Int) {
    /** Vrai si les deux tuiles se recouvrent vues de dessus (quelle que soit la couche). */
    fun overlaps(other: TilePos): Boolean = abs(x - other.x) < 2 && abs(y - other.y) < 2
}

/** Forme d'un plateau : la liste des emplacements de tuiles, sans les faces. */
data class Layout(val id: String, val name: String, val positions: List<TilePos>) {

    /** Problèmes qui empêchent d'utiliser ce plateau dans les deux modes de jeu. */
    fun problems(): List<String> = buildList {
        if (positions.isEmpty()) add("Le plateau ne contient aucune tuile")
        if (positions.size % 6 != 0) {
            add("${positions.size} tuiles : le nombre doit être un multiple de 6")
        }
        for (i in positions.indices) {
            for (j in i + 1 until positions.size) {
                val a = positions[i]
                val b = positions[j]
                if (a.z == b.z && a.overlaps(b)) add("Tuiles superposées sur la couche ${a.z} : $a et $b")
            }
        }
    }
}

class LayoutFormatException(message: String) : IllegalArgumentException(message)

/**
 * Lit le format texte des plateaux :
 *
 * ```
 * # commentaire
 * nom: Pyramide
 * couche
 * X.X.X.
 * ......
 * X.X.X.
 * couche
 * ..X.X.
 * ```
 *
 * Chaque caractère est une demi-case. `X` marque le coin haut-gauche d'une tuile (qui occupe
 * 2 × 2 demi-cases), `.` ou espace marque une case vide. Chaque ligne `couche` commence une
 * nouvelle couche, de bas en haut.
 */
object LayoutParser {

    fun parse(id: String, text: String): Layout {
        var name = id
        var z = -1
        var y = 0
        val positions = mutableListOf<TilePos>()

        text.lines().forEachIndexed { index, rawLine ->
            val lineNumber = index + 1
            val line = rawLine.trimEnd()
            val keyword = line.trim()
            when {
                keyword.startsWith("#") -> Unit
                keyword.startsWith("nom:") -> name = keyword.removePrefix("nom:").trim()
                keyword == "couche" -> {
                    z++
                    y = 0
                }
                z < 0 -> {
                    if (keyword.isNotEmpty()) {
                        throw LayoutFormatException("Ligne $lineNumber : « couche » attendu avant la grille")
                    }
                }
                else -> {
                    line.forEachIndexed { x, c ->
                        when (c) {
                            'X', 'x' -> positions += TilePos(x, y, z)
                            '.', ' ' -> Unit
                            else -> throw LayoutFormatException(
                                "Ligne $lineNumber, colonne ${x + 1} : caractère « $c » inconnu",
                            )
                        }
                    }
                    y++
                }
            }
        }

        if (positions.isEmpty()) throw LayoutFormatException("Aucune tuile dans le plateau « $id »")

        val layout = Layout(id, name, positions)
        layout.problems().firstOrNull { it.startsWith("Tuiles superposées") }?.let {
            throw LayoutFormatException(it)
        }
        return layout
    }
}
