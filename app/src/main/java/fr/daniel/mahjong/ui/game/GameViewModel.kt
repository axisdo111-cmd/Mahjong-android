package fr.daniel.mahjong.ui.game

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.daniel.mahjong.engine.Board
import fr.daniel.mahjong.engine.Difficulty
import fr.daniel.mahjong.engine.Game
import fr.daniel.mahjong.engine.GameConfig
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.GameStatus
import fr.daniel.mahjong.layouts.LayoutRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Garde la partie en mémoire (elle survit aux changements de configuration) et prévient
 * l'interface à chaque changement via [version].
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = LayoutRepository(app.assets)

    var game: Game by mutableStateOf(createGame())
        private set

    /** Incrémenté à chaque changement de la partie : l'interface le lit pour se redessiner. */
    var version by mutableIntStateOf(0)
        private set

    /** Temps écoulé affiché, en secondes. */
    var elapsedSeconds by mutableLongStateOf(0)
        private set

    var hintTiles: List<Int> by mutableStateOf(emptyList())
        private set

    private var clock: Job? = null

    private fun createGame(): Game {
        val id = repository.ids.random()
        val config = GameConfig(
            layoutId = id,
            mode = GameMode.PAIRS,
            difficulty = Difficulty.NORMAL,
            showChrono = true,
            timeLimit = false,
            seed = Random.nextLong(),
        )
        return Game.newGame(Board(repository.load(id)), config)
    }

    fun layoutName(): String = game.board.layout.name

    fun tap(index: Int) {
        game.tap(index)
        hintTiles = emptyList()
        changed()
    }

    fun undo() {
        if (game.undo()) {
            hintTiles = emptyList()
            changed()
        }
    }

    fun hint() {
        game.hint()?.let { hintTiles = it }
        changed()
    }

    fun shuffle() {
        if (game.shuffle()) {
            hintTiles = emptyList()
            changed()
        }
    }

    fun newGame() {
        game = createGame()
        hintTiles = emptyList()
        elapsedSeconds = 0
        changed()
    }

    /** Démarre le chrono (appelé quand l'écran est visible). */
    fun resume() {
        if (clock?.isActive == true) return
        clock = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(200)
                val now = SystemClock.elapsedRealtime()
                val before = game.status
                game.tick(now - last)
                last = now
                elapsedSeconds = game.elapsedMs / 1000
                if (game.status != before) changed()
            }
        }
    }

    /** Arrête le chrono (appli en arrière-plan). */
    fun pause() {
        clock?.cancel()
        clock = null
    }

    val isOver: Boolean get() = game.status != GameStatus.PLAYING

    private fun changed() {
        version++
    }
}
