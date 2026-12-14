package fr.daniel.mahjong.engine

/**
 * Étoiles d'une partie gagnée (0 si perdue) :
 * une pour la victoire, une sans aucune aide (indice, remélange, annulation),
 * une en moins de [TARGET_SECONDS_PER_TILE] secondes par tuile.
 */
object Stars {
    const val TARGET_SECONDS_PER_TILE = 5.0

    fun of(game: Game): Int = of(
        won = game.status == GameStatus.WON,
        aids = game.hintsUsed + game.shufflesUsed + game.undosUsed,
        elapsedMs = game.elapsedMs,
        tileCount = game.board.size,
    )

    fun of(won: Boolean, aids: Int, elapsedMs: Long, tileCount: Int): Int {
        if (!won) return 0
        var stars = 1
        if (aids == 0) stars++
        if (elapsedMs <= targetMs(tileCount)) stars++
        return stars
    }

    fun targetMs(tileCount: Int): Long = (tileCount * TARGET_SECONDS_PER_TILE * 1000).toLong()
}
