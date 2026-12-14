package fr.daniel.mahjong.ui.game

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.daniel.mahjong.engine.Board
import fr.daniel.mahjong.engine.Difficulty
import fr.daniel.mahjong.engine.Game
import fr.daniel.mahjong.engine.GameConfig
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.GameStatus
import fr.daniel.mahjong.engine.TapResult
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.layouts.LayoutRepository
import fr.daniel.mahjong.ui.tiles.ThemeChoice
import fr.daniel.mahjong.ui.tiles.ThemeData
import fr.daniel.mahjong.ui.tiles.ThemeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class Screen { SETUP, GAME }

/** Choix faits avant la partie ; [layoutId] null = plateau surprise. */
data class GameSettings(
    val mode: GameMode = GameMode.PAIRS,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val showChrono: Boolean = true,
    val timeLimit: Boolean = false,
    val layoutId: String? = null,
    val themeId: String = ThemeRepository.CLASSIC_ID,
)

data class LayoutChoice(val id: String, val name: String, val tileCount: Int)

/** Tuile en vol du plateau vers la barre (mode triple). */
data class Flight(val id: Int, val tile: Int, val face: Int, val from: Rect)

/**
 * Garde la partie en mémoire (elle survit aux changements de configuration) et prévient
 * l'interface à chaque changement via [version].
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = LayoutRepository(app.assets)
    private val themeRepository = ThemeRepository(app.assets)

    val themes: List<ThemeChoice> get() = themeRepository.choices

    /** Thème affiché ; les images d'un thème importé se chargent en arrière-plan. */
    var themeData: ThemeData by mutableStateOf(ThemeData.Classic)
        private set

    var themeLoading by mutableStateOf(false)
        private set

    val layouts: List<LayoutChoice> by lazy {
        repository.ids.map { id ->
            val layout = repository.load(id)
            LayoutChoice(id, layout.name, layout.positions.size)
        }.sortedBy { it.tileCount }
    }

    var screen by mutableStateOf(Screen.SETUP)
        private set

    var settings by mutableStateOf(GameSettings())
        private set

    var game: Game? by mutableStateOf(null)
        private set

    /** Incrémenté à chaque changement de la partie : l'interface le lit pour se redessiner. */
    var version by mutableIntStateOf(0)
        private set

    /** Temps écoulé, en secondes. */
    var elapsedSeconds by mutableLongStateOf(0)
        private set

    var hintTiles: List<Int> by mutableStateOf(emptyList())
        private set

    // --- Mode triple : barre affichée (en retard sur le moteur pendant les animations) ---

    /** Tuiles affichées dans la barre, dans l'ordre. */
    var displayBar: List<Int> by mutableStateOf(emptyList())
        private set

    var flight: Flight? by mutableStateOf(null)
        private set

    /** Tuiles de la barre en train de disparaître (groupe de trois complété). */
    var clearing: List<Int> by mutableStateOf(emptyList())
        private set

    private var pendingCleared: List<Int> = emptyList()
    private var nextFlightId = 0
    private var clock: Job? = null

    /** Vrai quand aucune animation n'est en cours (pour afficher la fin de partie au bon moment). */
    val animationsDone: Boolean get() = flight == null && clearing.isEmpty()

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
    }

    fun selectTheme(id: String) {
        settings = settings.copy(themeId = id)
        if (themeData.id == id) return
        themeLoading = true
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { runCatching { themeRepository.load(id) }.getOrNull() }
            // Ignore un chargement devenu inutile (autre thème choisi entre-temps).
            if (data != null && settings.themeId == id) themeData = data
            if (settings.themeId == id) themeLoading = false
        }
    }

    fun startGame() {
        val id = settings.layoutId ?: layouts.random().id
        val config = GameConfig(
            layoutId = id,
            mode = settings.mode,
            difficulty = settings.difficulty,
            showChrono = settings.showChrono,
            timeLimit = settings.timeLimit,
            seed = Random.nextLong(),
        )
        game = Game.newGame(Board(repository.load(id)), config)
        resetDisplay()
        elapsedSeconds = 0
        screen = Screen.GAME
        changed()
    }

    fun showSetup() {
        screen = Screen.SETUP
    }

    fun resumeGame() {
        if (game != null) screen = Screen.GAME
    }

    /** Partie en cours qu'on peut reprendre depuis l'écran de réglages. */
    val canResume: Boolean get() = game?.status == GameStatus.PLAYING

    fun layoutName(): String = game?.board?.layout?.name.orEmpty()

    fun tap(index: Int, from: Rect) {
        val game = game ?: return
        finishAnimations()
        val result = game.tap(index)
        if (result is TapResult.MovedToBar) {
            val kind = TileFaces.kind(game.faceAt(index))
            val bar = displayBar.toMutableList()
            val lastSame = bar.indexOfLast { TileFaces.kind(game.faceAt(it)) == kind }
            bar.add(if (lastSame >= 0) lastSame + 1 else bar.size, index)
            displayBar = bar
            flight = Flight(nextFlightId++, index, game.faceAt(index), from)
            pendingCleared = result.cleared
        }
        if (result != TapResult.Ignored) hintTiles = emptyList()
        changed()
    }

    /** La tuile en vol est arrivée dans la barre. */
    fun onFlightLanded(id: Int) {
        if (flight?.id != id) return
        flight = null
        if (pendingCleared.isNotEmpty()) {
            clearing = pendingCleared
            pendingCleared = emptyList()
        } else {
            displayBar = game?.bar.orEmpty()
        }
    }

    /** Le groupe de trois a fini de disparaître. */
    fun onClearDone() {
        clearing = emptyList()
        displayBar = game?.bar.orEmpty()
    }

    fun undo() {
        val game = game ?: return
        finishAnimations()
        if (game.undo()) {
            hintTiles = emptyList()
            displayBar = game.bar
            changed()
        }
    }

    fun hint() {
        val game = game ?: return
        game.hint()?.let { hintTiles = it }
        changed()
    }

    fun shuffle() {
        val game = game ?: return
        finishAnimations()
        if (game.shuffle()) {
            hintTiles = emptyList()
            changed()
        }
    }

    /** Démarre le chrono (appelé quand l'appli est au premier plan). */
    fun resume() {
        if (clock?.isActive == true) return
        clock = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(200)
                val now = SystemClock.elapsedRealtime()
                val game = game
                // Le temps ne compte que sur l'écran de jeu.
                if (game != null && screen == Screen.GAME) {
                    val before = game.status
                    game.tick(now - last)
                    elapsedSeconds = game.elapsedMs / 1000
                    if (game.status != before) changed()
                }
                last = now
            }
        }
    }

    /** Arrête le chrono (appli en arrière-plan). */
    fun pause() {
        clock?.cancel()
        clock = null
    }

    /** Termine immédiatement les animations en cours (nouvel appui, annulation…). */
    private fun finishAnimations() {
        flight = null
        clearing = emptyList()
        pendingCleared = emptyList()
        displayBar = game?.bar.orEmpty()
    }

    private fun resetDisplay() {
        hintTiles = emptyList()
        flight = null
        clearing = emptyList()
        pendingCleared = emptyList()
        displayBar = emptyList()
    }

    private fun changed() {
        version++
    }
}
