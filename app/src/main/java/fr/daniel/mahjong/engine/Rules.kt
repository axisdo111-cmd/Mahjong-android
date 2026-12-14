package fr.daniel.mahjong.engine

import kotlinx.serialization.Serializable

@Serializable
enum class GameMode(val groupSize: Int) {
    /** Deux tuiles libres identiques disparaissent. */
    PAIRS(2),

    /** Les tuiles vont dans la barre de réserve ; trois identiques disparaissent. */
    TRIPLE(3),
}

/**
 * Réglages de difficulté. Une limite à null signifie « illimité ».
 * Valeurs à ajuster en jouant (voir CONCEPTION.md).
 */
@Serializable
enum class Difficulty(
    val shuffles: Int?,
    val hints: Int?,
    val undos: Int?,
    val barSize: Int,
    val secondsPerTile: Double,
) {
    FACILE(shuffles = null, hints = null, undos = null, barSize = 9, secondsPerTile = 8.0),
    NORMAL(shuffles = 3, hints = 3, undos = null, barSize = 7, secondsPerTile = 6.0),
    DIFFICILE(shuffles = 1, hints = 1, undos = 1, barSize = 6, secondsPerTile = 4.5),
    EXPERT(shuffles = 0, hints = 0, undos = 0, barSize = 5, secondsPerTile = 3.5),
}

@Serializable
data class GameConfig(
    val layoutId: String,
    val mode: GameMode,
    val difficulty: Difficulty,
    val showChrono: Boolean,
    val timeLimit: Boolean,
    val seed: Long,
    /** Date du défi du jour (AAAA-MM-JJ), ou null pour une partie libre. */
    val daily: String? = null,
)

@Serializable
enum class GameStatus { PLAYING, WON, LOST_BAR_FULL, LOST_NO_MOVES, LOST_TIME }
