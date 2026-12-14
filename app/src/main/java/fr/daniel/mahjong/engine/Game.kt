package fr.daniel.mahjong.engine

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Ce qui s'est passé après un appui sur une tuile. */
sealed interface TapResult {
    /** Tuile bloquée, absente, ou partie terminée. */
    data object Ignored : TapResult
    data class Selected(val index: Int) : TapResult
    data object Deselected : TapResult

    /** Mode paires : les deux tuiles ont disparu. */
    data class Matched(val first: Int, val second: Int) : TapResult

    /** Mode triple : la tuile est dans la barre ; [cleared] liste les 3 tuiles éliminées, s'il y en a. */
    data class MovedToBar(val index: Int, val cleared: List<Int>) : TapResult
}

/** État sauvegardable d'une partie (l'historique d'annulation n'est pas conservé). */
@Serializable
data class SavedGame(
    val config: GameConfig,
    val faces: List<Int>,
    val present: List<Boolean>,
    val bar: List<Int>,
    val shufflesUsed: Int,
    val hintsUsed: Int,
    val undosUsed: Int,
    val elapsedMs: Long,
    val status: GameStatus,
)

/**
 * Une partie en cours, indépendante de l'affichage.
 * L'interface appelle [tap], [undo], [hint], [shuffle] et [tick], puis relit l'état.
 */
class Game private constructor(
    val board: Board,
    val config: GameConfig,
    private val faces: IntArray,
    private val present: BooleanArray,
    private val barTiles: MutableList<Int>,
    shufflesUsed: Int,
    hintsUsed: Int,
    undosUsed: Int,
    elapsedMs: Long,
    status: GameStatus,
) {
    private class Snapshot(val present: BooleanArray, val bar: List<Int>)

    private val history = ArrayDeque<Snapshot>()

    var shufflesUsed: Int = shufflesUsed
        private set
    var hintsUsed: Int = hintsUsed
        private set
    var undosUsed: Int = undosUsed
        private set
    var elapsedMs: Long = elapsedMs
        private set
    var status: GameStatus = status
        private set

    /** Mode paires : tuile actuellement sélectionnée. */
    var selected: Int? = null
        private set

    /** Mode paires : aucune paire libre n'est disponible (proposer remélange ou annulation). */
    var noMovesAvailable: Boolean = false
        private set

    val mode: GameMode get() = config.mode
    val difficulty: Difficulty get() = config.difficulty
    val barCapacity: Int get() = difficulty.barSize

    /** Durée maximale, ou null si la partie n'a pas de temps limite. */
    val timeLimitMs: Long? =
        if (config.timeLimit) (board.size * difficulty.secondsPerTile * 1000).toLong() else null

    init {
        if (status == GameStatus.PLAYING && mode == GameMode.PAIRS) noMovesAvailable = findPair() == null
    }

    fun faceAt(index: Int): Int = faces[index]
    fun isPresent(index: Int): Boolean = present[index]
    fun isFree(index: Int): Boolean = board.isFree(index, present)
    fun freeTiles(): BooleanArray = board.freeTiles(present)
    fun bounds(): Bounds? = board.bounds(present)

    /** Mode triple : indices des tuiles dans la barre, les tuiles identiques côte à côte. */
    val bar: List<Int> get() = barTiles.toList()
    val remainingTiles: Int get() = present.count { it }

    val shufflesLeft: Int? get() = difficulty.shuffles?.let { maxOf(0, it - shufflesUsed) }
    val hintsLeft: Int? get() = difficulty.hints?.let { maxOf(0, it - hintsUsed) }
    val undosLeft: Int? get() = difficulty.undos?.let { maxOf(0, it - undosUsed) }

    val canUndo: Boolean
        get() = history.isNotEmpty() && undosLeft != 0 &&
            (status == GameStatus.PLAYING || status == GameStatus.LOST_BAR_FULL)

    val canShuffle: Boolean
        get() = status == GameStatus.PLAYING && shufflesLeft != 0 && remainingTiles >= 2

    fun tap(index: Int): TapResult {
        if (status != GameStatus.PLAYING || index !in 0 until board.size || !isFree(index)) {
            return TapResult.Ignored
        }
        return when (mode) {
            GameMode.PAIRS -> tapPairs(index)
            GameMode.TRIPLE -> tapTriple(index)
        }
    }

    private fun tapPairs(index: Int): TapResult {
        val first = selected
        return when {
            first == null -> {
                selected = index
                TapResult.Selected(index)
            }
            first == index -> {
                selected = null
                TapResult.Deselected
            }
            !TileFaces.matches(faces[first], faces[index]) -> {
                selected = index
                TapResult.Selected(index)
            }
            else -> {
                pushHistory()
                present[first] = false
                present[index] = false
                selected = null
                afterMove()
                TapResult.Matched(first, index)
            }
        }
    }

    private fun tapTriple(index: Int): TapResult {
        pushHistory()
        present[index] = false
        val kind = TileFaces.kind(faces[index])
        val lastSame = barTiles.indexOfLast { TileFaces.kind(faces[it]) == kind }
        barTiles.add(if (lastSame >= 0) lastSame + 1 else barTiles.size, index)

        val sameKind = barTiles.filter { TileFaces.kind(faces[it]) == kind }
        val cleared = if (sameKind.size >= 3) sameKind.take(3) else emptyList()
        barTiles.removeAll(cleared)
        afterMove()
        return TapResult.MovedToBar(index, cleared)
    }

    private fun afterMove() {
        if (remainingTiles == 0 && barTiles.isEmpty()) {
            status = GameStatus.WON
            noMovesAvailable = false
            return
        }
        when (mode) {
            GameMode.TRIPLE -> if (barTiles.size >= barCapacity) status = GameStatus.LOST_BAR_FULL
            GameMode.PAIRS -> {
                noMovesAvailable = findPair() == null
                if (noMovesAvailable && !canShuffle && !canUndo) status = GameStatus.LOST_NO_MOVES
            }
        }
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        val snapshot = history.removeLast()
        snapshot.present.copyInto(present)
        barTiles.clear()
        barTiles.addAll(snapshot.bar)
        undosUsed++
        selected = null
        status = GameStatus.PLAYING
        noMovesAvailable = mode == GameMode.PAIRS && findPair() == null
        return true
    }

    /**
     * Tuiles à jouer conseillées (2 en mode paires, 1 à 3 en mode triple),
     * ou null s'il n'y a plus d'indice ou aucun coup utile.
     */
    fun hint(): List<Int>? {
        if (status != GameStatus.PLAYING || hintsLeft == 0) return null
        val result = when (mode) {
            GameMode.PAIRS -> findPair()?.toList()
            GameMode.TRIPLE -> findTripleHint()
        } ?: return null
        hintsUsed++
        return result
    }

    /** Remélange les tuiles restantes. Renvoie false si le remélange n'est pas permis. */
    fun shuffle(): Boolean {
        if (!canShuffle) return false
        val random = Random(config.seed + 7919L * (shufflesUsed + 1))
        val result = Dealer.reshuffle(
            board, faces, present, mode, barTiles.map { faces[it] }, barCapacity, random,
        )
        result.faces.copyInto(faces)
        shufflesUsed++
        history.clear()
        selected = null
        if (mode == GameMode.PAIRS) {
            noMovesAvailable = findPair() == null
            if (noMovesAvailable && !canShuffle) status = GameStatus.LOST_NO_MOVES
        }
        return true
    }

    /** À appeler régulièrement par l'interface pendant que la partie est affichée. */
    fun tick(deltaMs: Long) {
        if (status != GameStatus.PLAYING) return
        elapsedMs += deltaMs
        val limit = timeLimitMs
        if (limit != null && elapsedMs >= limit) status = GameStatus.LOST_TIME
    }

    fun toSaved(): SavedGame = SavedGame(
        config = config,
        faces = faces.toList(),
        present = present.toList(),
        bar = barTiles.toList(),
        shufflesUsed = shufflesUsed,
        hintsUsed = hintsUsed,
        undosUsed = undosUsed,
        elapsedMs = elapsedMs,
        status = status,
    )

    private fun pushHistory() {
        history.addLast(Snapshot(present.copyOf(), barTiles.toList()))
    }

    private fun findPair(): Pair<Int, Int>? {
        val firstOfKind = HashMap<Int, Int>()
        for (i in 0 until board.size) {
            if (!isFree(i)) continue
            val kind = TileFaces.kind(faces[i])
            val other = firstOfKind[kind]
            if (other != null) return other to i
            firstOfKind[kind] = i
        }
        return null
    }

    private fun findTripleHint(): List<Int>? {
        val freeByKind = (0 until board.size).filter { isFree(it) }
            .groupBy { TileFaces.kind(faces[it]) }
        if (freeByKind.isEmpty()) return null
        val inBar = barTiles.groupingBy { TileFaces.kind(faces[it]) }.eachCount()

        // 1. Compléter un groupe déjà dans la barre, en prenant le moins de place possible.
        inBar.entries.sortedByDescending { it.value }.forEach { (kind, count) ->
            val free = freeByKind[kind].orEmpty()
            if (free.size >= 3 - count) return free.take(3 - count)
        }
        // 2. Trois tuiles identiques libres d'un coup.
        freeByKind.values.firstOrNull { it.size >= 3 }?.let { return it.take(3) }
        // 3. Rapprocher un groupe de la barre.
        inBar.keys.firstNotNullOfOrNull { freeByKind[it]?.take(1) }?.let { return it }
        // 4. La sorte la plus nombreuse parmi les tuiles libres.
        return freeByKind.values.maxBy { it.size }.take(1)
    }

    companion object {
        fun newGame(board: Board, config: GameConfig): Game {
            require(board.layout.id == config.layoutId) { "Le plateau ne correspond pas à la configuration" }
            val deal = Dealer.deal(board, config.mode, Random(config.seed))
            return Game(
                board, config, deal.faces, BooleanArray(board.size) { true }, mutableListOf(),
                shufflesUsed = 0, hintsUsed = 0, undosUsed = 0, elapsedMs = 0, status = GameStatus.PLAYING,
            )
        }

        fun restore(board: Board, saved: SavedGame): Game {
            require(board.layout.id == saved.config.layoutId) { "Le plateau ne correspond pas à la sauvegarde" }
            require(saved.faces.size == board.size && saved.present.size == board.size) {
                "Sauvegarde incompatible avec le plateau"
            }
            return Game(
                board, saved.config, saved.faces.toIntArray(), saved.present.toBooleanArray(),
                saved.bar.toMutableList(), saved.shufflesUsed, saved.hintsUsed, saved.undosUsed,
                saved.elapsedMs, saved.status,
            )
        }
    }
}
