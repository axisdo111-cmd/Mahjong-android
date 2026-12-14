package fr.daniel.mahjong.data

import fr.daniel.mahjong.engine.GameMode
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Résultat d'une partie terminée ou abandonnée. */
data class GameResult(
    val layoutId: String,
    val mode: GameMode,
    val won: Boolean,
    val elapsedMs: Long,
    val stars: Int,
    /** Date du défi du jour, ou null. */
    val daily: String? = null,
)

@Serializable
data class ModeStats(
    val played: Int = 0,
    val won: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    /** Temps cumulé des parties gagnées. */
    val wonMs: Long = 0,
) {
    val winRate: Int get() = if (played == 0) 0 else won * 100 / played
    val averageWinMs: Long? get() = if (won == 0) null else wonMs / won
}

/** Meilleurs résultats sur un plateau, pour un mode. */
@Serializable
data class LayoutRecord(val wins: Int = 0, val bestMs: Long? = null, val stars: Int = 0)

@Serializable
data class Stats(
    /** Clé : nom du mode (PAIRS, TRIPLE). */
    val modes: Map<String, ModeStats> = emptyMap(),
    /** Clé : « plateau/MODE ». */
    val layouts: Map<String, LayoutRecord> = emptyMap(),
    /** Défis réussis, sous la forme « AAAA-MM-JJ/MODE ». */
    val dailyWins: Set<String> = emptySet(),
) {
    fun mode(mode: GameMode): ModeStats = modes[mode.name] ?: ModeStats()

    fun layout(layoutId: String, mode: GameMode): LayoutRecord =
        layouts[layoutKey(layoutId, mode)] ?: LayoutRecord()

    fun dailyWon(date: String, mode: GameMode): Boolean = "$date/${mode.name}" in dailyWins

    /** Défis réussis dans un mode. */
    fun dailyCount(mode: GameMode): Int = dailyWins.count { it.endsWith("/${mode.name}") }

    /** Jours consécutifs de défis réussis (tous modes), jusqu'à aujourd'hui ou hier. */
    fun dailyStreak(today: LocalDate): Int {
        val days = dailyWins.mapTo(HashSet()) { it.substringBefore('/') }
        var day = if (today.toString() in days) today else today.minusDays(1)
        var count = 0
        while (day.toString() in days) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    fun record(result: GameResult): Stats {
        val old = mode(result.mode)
        val streak = if (result.won) old.currentStreak + 1 else 0
        val newMode = old.copy(
            played = old.played + 1,
            won = old.won + if (result.won) 1 else 0,
            currentStreak = streak,
            bestStreak = maxOf(old.bestStreak, streak),
            wonMs = old.wonMs + if (result.won) result.elapsedMs else 0,
        )
        var newLayouts = layouts
        var newDaily = dailyWins
        if (result.won) {
            val key = layoutKey(result.layoutId, result.mode)
            val rec = layouts[key] ?: LayoutRecord()
            newLayouts = layouts + (key to LayoutRecord(
                wins = rec.wins + 1,
                bestMs = rec.bestMs?.let { minOf(it, result.elapsedMs) } ?: result.elapsedMs,
                stars = maxOf(rec.stars, result.stars),
            ))
            result.daily?.let { newDaily = dailyWins + "$it/${result.mode.name}" }
        }
        return copy(modes = modes + (result.mode.name to newMode), layouts = newLayouts, dailyWins = newDaily)
    }

    companion object {
        fun layoutKey(layoutId: String, mode: GameMode) = "$layoutId/${mode.name}"
    }
}
