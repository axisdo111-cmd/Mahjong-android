package fr.daniel.mahjong.engine

/** Familles de tuiles, dans l'ordre des identifiants de faces. */
enum class Suit(val count: Int) {
    DOTS(9),        // Cercles
    BAMBOO(9),      // Bambous
    CHARACTERS(9),  // Caractères (萬)
    WIND(4),        // Vents : Est, Sud, Ouest, Nord
    DRAGON(3),      // Dragons : Rouge, Vert, Blanc
    FLOWER(4),      // Fleurs
    SEASON(4),      // Saisons
}

/**
 * Les 42 faces de tuiles, identifiées par un entier de 0 à 41.
 *
 * Une « sorte » (kind) regroupe les faces qui s'associent : chaque face ordinaire est sa propre
 * sorte, les 4 fleurs forment une sorte, les 4 saisons une autre. Il y a donc 36 sortes.
 */
object TileFaces {
    const val FACE_COUNT = 42
    const val KIND_COUNT = 36
    const val FLOWER_KIND = 34
    const val SEASON_KIND = 35

    private val suitStart: IntArray = Suit.entries
        .runningFold(0) { start, suit -> start + suit.count }
        .toIntArray()

    fun face(suit: Suit, rank: Int): Int {
        require(rank in 1..suit.count) { "Rang $rank invalide pour $suit" }
        return suitStart[suit.ordinal] + rank - 1
    }

    fun suit(face: Int): Suit {
        checkFace(face)
        return Suit.entries.last { suitStart[it.ordinal] <= face }
    }

    /** Rang de 1 à 9 (ou 1 à 4 / 1 à 3 pour les honneurs, fleurs et saisons). */
    fun rank(face: Int): Int = face - suitStart[suit(face).ordinal] + 1

    fun kind(face: Int): Int {
        checkFace(face)
        return when {
            face < FLOWER_KIND -> face
            face < FLOWER_KIND + 4 -> FLOWER_KIND
            else -> SEASON_KIND
        }
    }

    fun facesOfKind(kind: Int): List<Int> = when (kind) {
        in 0 until FLOWER_KIND -> listOf(kind)
        FLOWER_KIND -> (34..37).toList()
        SEASON_KIND -> (38..41).toList()
        else -> throw IllegalArgumentException("Sorte $kind invalide")
    }

    fun matches(faceA: Int, faceB: Int): Boolean = kind(faceA) == kind(faceB)

    private fun checkFace(face: Int) =
        require(face in 0 until FACE_COUNT) { "Face $face invalide" }
}
