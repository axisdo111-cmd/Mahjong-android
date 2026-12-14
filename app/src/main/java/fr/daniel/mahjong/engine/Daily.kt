package fr.daniel.mahjong.engine

import java.time.LocalDate
import kotlin.random.Random

/** Défi du jour : même plateau et même mélange pour tout le monde à une date donnée. */
object Daily {
    val difficulty = Difficulty.NORMAL

    fun key(date: LocalDate): String = date.toString()

    /** Graine du mélange, différente selon le mode. */
    fun seed(date: LocalDate, mode: GameMode): Long =
        date.toEpochDay() * 2_654_435_761L + mode.ordinal * 97L + 12_345L

    /** Plateau du jour parmi [layoutIds] (ordre stable, par exemple trié par nom de fichier). */
    fun layoutId(date: LocalDate, layoutIds: List<String>): String {
        require(layoutIds.isNotEmpty()) { "Aucun plateau" }
        return layoutIds[Random(date.toEpochDay()).nextInt(layoutIds.size)]
    }

    fun config(date: LocalDate, mode: GameMode, layoutIds: List<String>) = GameConfig(
        layoutId = layoutId(date, layoutIds),
        mode = mode,
        difficulty = difficulty,
        showChrono = true,
        timeLimit = false,
        seed = seed(date, mode),
        daily = key(date),
    )
}
