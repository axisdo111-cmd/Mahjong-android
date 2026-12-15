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
import fr.daniel.mahjong.data.GameResult
import fr.daniel.mahjong.data.GameSettings
import fr.daniel.mahjong.data.Stats
import fr.daniel.mahjong.data.Storage
import fr.daniel.mahjong.engine.Board
import fr.daniel.mahjong.engine.Daily
import fr.daniel.mahjong.engine.Game
import fr.daniel.mahjong.engine.GameConfig
import fr.daniel.mahjong.engine.GameStatus
import fr.daniel.mahjong.engine.Layout
import fr.daniel.mahjong.engine.Stars
import fr.daniel.mahjong.engine.TapResult
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.layouts.LayoutRepository
import fr.daniel.mahjong.ui.tiles.ThemeChoice
import fr.daniel.mahjong.ui.tiles.ThemeData
import fr.daniel.mahjong.ui.tiles.ThemeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

enum class Screen { HOME, NEW_GAME, LAYOUTS, GAME, STATS, SETTINGS }

enum class LayoutSize(val label: String, val range: IntRange) {
    SMALL("Petits", 0..72),
    MEDIUM("Moyens", 73..120),
    LARGE("Grands", 121..Int.MAX_VALUE),
}

data class LayoutChoice(val id: String, val name: String, val tileCount: Int, val layout: Layout) {
    val size: LayoutSize get() = LayoutSize.entries.first { tileCount in it.range }
}

/** Tuile en vol du plateau vers la barre (mode triple). */
data class Flight(val id: Int, val tile: Int, val face: Int, val from: Rect)

/** Paire en train de disparaître (mode paires). */
data class Vanish(val id: Int, val tiles: List<Int>)

/** Tuile bloquée touchée : elle tremble. */
data class Shake(val id: Int, val tile: Int)

/** Bilan affiché à la fin d'une partie gagnée. */
data class WinInfo(val stars: Int, val firstWin: Boolean, val newRecord: Boolean)

/**
 * Garde la partie en mémoire (elle survit aux changements de configuration), la sauvegarde,
 * tient les statistiques et prévient l'interface à chaque changement via [version].
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = LayoutRepository(app.assets)
    private val themeRepository = ThemeRepository(app.assets)
    private val storage = Storage(app.filesDir)

    private val sounds = SoundPlayer(app)

    /** Événements de jeu, pour les vibrations (l'écran les déclenche). */
    private val _feedback = MutableSharedFlow<Feedback>(extraBufferCapacity = 8)
    val feedback: SharedFlow<Feedback> = _feedback

    /** Écritures sur disque, une à la fois et dans l'ordre. */
    private val io = Dispatchers.IO.limitedParallelism(1)

    val themes: List<ThemeChoice> get() = themeRepository.choices

    /** Thème affiché ; les images d'un thème importé se chargent en arrière-plan. */
    var themeData: ThemeData by mutableStateOf(ThemeData.Classic)
        private set

    var themeLoading by mutableStateOf(false)
        private set

    /** Plateaux triés par nombre de tuiles. */
    val layouts: List<LayoutChoice> by lazy {
        repository.ids.map { id ->
            val layout = repository.load(id)
            LayoutChoice(id, layout.name, layout.positions.size, layout)
        }.sortedWith(compareBy({ it.tileCount }, { it.name }))
    }

    // --- Navigation ---

    var screen by mutableStateOf(Screen.HOME)
        private set
    private val backStack = ArrayDeque<Screen>()

    var settings by mutableStateOf(GameSettings())
        private set

    var stats by mutableStateOf(Stats())
        private set

    // --- Partie ---

    var game: Game? by mutableStateOf(null)
        private set

    /** Incrémenté à chaque changement de la partie : l'interface le lit pour se redessiner. */
    var version by mutableIntStateOf(0)
        private set

    /** Temps écoulé, en secondes. */
    var elapsedSeconds by mutableLongStateOf(0)
        private set

    var paused by mutableStateOf(false)
        private set

    var hintTiles: List<Int> by mutableStateOf(emptyList())
        private set

    /** Bilan de la dernière victoire (null tant que la partie n'est pas gagnée). */
    var winInfo: WinInfo? by mutableStateOf(null)
        private set

    /** Le résultat de la partie en cours est déjà compté dans les statistiques. */
    private var resultRecorded = false

    // --- Mode triple : barre affichée (en retard sur le moteur pendant les animations) ---

    /** Tuiles affichées dans la barre, dans l'ordre. */
    var displayBar: List<Int> by mutableStateOf(emptyList())
        private set

    var flight: Flight? by mutableStateOf(null)
        private set

    /** Tuiles de la barre en train de disparaître (groupe de trois complété). */
    var clearing: List<Int> by mutableStateOf(emptyList())
        private set

    // --- Animations du plateau ---

    var vanish: Vanish? by mutableStateOf(null)
        private set
    var shake: Shake? by mutableStateOf(null)
        private set

    /** Incrémenté à chaque remélange : les tuiles se retournent. */
    var shuffleCount by mutableIntStateOf(0)
        private set
    private var nextAnimId = 0

    private var pendingCleared: List<Int> = emptyList()
    private var nextFlightId = 0
    private var clock: Job? = null

    /** Vrai quand aucune animation n'est en cours (pour afficher la fin de partie au bon moment). */
    val animationsDone: Boolean get() = flight == null && clearing.isEmpty()

    init {
        storage.stats.read()?.let { stats = it }
        storage.settings.read()?.let { saved ->
            settings = saved.copy(
                layoutId = saved.layoutId?.takeIf { it in repository.ids },
                themeId = saved.themeId.takeIf { id -> themes.any { it.id == id } } ?: ThemeRepository.CLASSIC_ID,
            )
        }
        if (settings.themeId != ThemeRepository.CLASSIC_ID) loadTheme(settings.themeId)
        restoreGame()
    }

    // --- Navigation ---

    fun navigate(to: Screen) {
        if (to == screen) return
        backStack.addLast(screen)
        screen = to
    }

    /** Écran précédent (Retour). */
    fun back() {
        leaveGameScreen()
        screen = backStack.removeLastOrNull() ?: Screen.HOME
    }

    fun home() {
        leaveGameScreen()
        backStack.clear()
        screen = Screen.HOME
    }

    private fun showGame() {
        backStack.clear()
        backStack.addLast(Screen.HOME)
        screen = Screen.GAME
    }

    private fun leaveGameScreen() {
        if (screen != Screen.GAME) return
        finishAnimations()
        game?.let { if (it.status != GameStatus.PLAYING) settle() }
        saveGame()
    }

    // --- Réglages ---

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
        saveSettings()
    }

    /** Plateau choisi sur l'écran des plateaux (null = surprise), puis retour aux réglages de partie. */
    fun chooseLayout(id: String?) {
        updateSettings(settings.copy(layoutId = id))
        if (backStack.lastOrNull() == Screen.NEW_GAME) back() else screen = Screen.NEW_GAME
    }

    fun selectTheme(id: String) {
        updateSettings(settings.copy(themeId = id))
        loadTheme(id)
    }

    private fun loadTheme(id: String) {
        if (themeData.id == id) {
            themeLoading = false
            return
        }
        themeLoading = true
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { runCatching { themeRepository.load(id) }.getOrNull() }
            // Ignore un chargement devenu inutile (autre thème choisi entre-temps).
            if (data != null && settings.themeId == id) themeData = data
            if (settings.themeId == id) themeLoading = false
        }
    }

    fun resetStats() {
        stats = Stats()
        saveStats()
    }

    // --- Lancement des parties ---

    /** Partie en cours qu'on peut reprendre. */
    val canResume: Boolean get() = game?.status == GameStatus.PLAYING

    fun today(): String = Daily.key(LocalDate.now())

    /** Partie libre avec les réglages choisis. */
    fun startNewGame() {
        val id = settings.layoutId ?: layouts.random().id
        start(
            GameConfig(
                layoutId = id,
                mode = settings.mode,
                difficulty = settings.difficulty,
                showChrono = settings.showChrono,
                timeLimit = settings.timeLimit,
                seed = Random.nextLong(),
            ),
        )
    }

    /** Défi du jour dans le mode choisi ; reprend la partie s'il est déjà commencé. */
    fun startDaily() {
        val config = Daily.config(LocalDate.now(), settings.mode, repository.ids)
        val current = game
        if (current != null && current.status == GameStatus.PLAYING &&
            current.config.daily == config.daily && current.mode == config.mode
        ) {
            resumeGame()
        } else {
            start(config)
        }
    }

    /** Même plateau, nouveau mélange (le défi du jour garde son mélange). */
    fun replay() {
        val config = game?.config ?: return
        start(if (config.daily != null) config else config.copy(seed = Random.nextLong()))
    }

    /** Plateau suivant dans la liste, mêmes réglages. */
    fun playNext() {
        val config = game?.config ?: return
        val i = layouts.indexOfFirst { it.id == config.layoutId }
        val next = layouts[(i + 1) % layouts.size]
        start(config.copy(layoutId = next.id, seed = Random.nextLong(), daily = null))
    }

    fun resumeGame() {
        if (!canResume) return
        paused = false
        showGame()
    }

    private fun start(config: GameConfig) {
        settle()
        game = Game.newGame(Board(repository.load(config.layoutId)), config)
        resultRecorded = false
        winInfo = null
        paused = false
        resetDisplay()
        elapsedSeconds = 0
        showGame()
        saveGame()
        changed()
    }

    fun layoutName(): String = game?.board?.layout?.name.orEmpty()

    // --- Coups ---

    fun tap(index: Int, from: Rect) {
        val game = game ?: return
        if (paused) return
        finishAnimations()
        val before = game.status
        val result = game.tap(index)
        when (result) {
            TapResult.Ignored -> if (game.status == GameStatus.PLAYING && game.isPresent(index)) {
                shake = Shake(nextAnimId++, index)
                emit(Feedback.BLOCKED)
            }
            is TapResult.Selected, TapResult.Deselected -> emit(Feedback.SELECT)
            is TapResult.Matched -> {
                vanish = Vanish(nextAnimId++, listOf(result.first, result.second))
                emit(Feedback.MATCH)
            }
            is TapResult.MovedToBar -> emit(if (result.cleared.isEmpty()) Feedback.TO_BAR else Feedback.TRIPLE)
        }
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
        endFeedback(before)
        checkEnd()
        changed()
    }

    /** L'animation de la paire retirée est finie. */
    fun onVanishDone(id: Int) {
        if (vanish?.id == id) vanish = null
    }

    fun onShakeDone(id: Int) {
        if (shake?.id == id) shake = null
    }

    /** Son et vibration du coup ; [Feedback] est aussi transmis à l'écran pour la vibration. */
    private fun emit(feedback: Feedback) {
        if (settings.sound) sounds.play(feedback)
        if (settings.haptics) _feedback.tryEmit(feedback)
    }

    private fun endFeedback(before: GameStatus) {
        val status = game?.status ?: return
        if (before != GameStatus.PLAYING || status == GameStatus.PLAYING) return
        emit(if (status == GameStatus.WON) Feedback.WIN else Feedback.LOSE)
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
            emit(Feedback.UNDO)
            hintTiles = emptyList()
            displayBar = game.bar
            changed()
        }
    }

    fun hint() {
        val game = game ?: return
        game.hint()?.let {
            hintTiles = it
            emit(Feedback.HINT)
        }
        changed()
    }

    fun shuffle() {
        val game = game ?: return
        finishAnimations()
        val before = game.status
        if (game.shuffle()) {
            shuffleCount++
            emit(Feedback.SHUFFLE)
            endFeedback(before)
            hintTiles = emptyList()
            checkEnd()
            changed()
        }
    }

    // --- Pause et chrono ---

    fun pauseGame() {
        if (game?.status != GameStatus.PLAYING) return
        finishAnimations()
        hintTiles = emptyList()
        paused = true
    }

    fun resumePlay() {
        paused = false
    }

    /** L'appli revient au premier plan : le chrono repart (sauf si la partie est en pause). */
    fun onForeground() {
        if (clock?.isActive == true) return
        clock = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(200)
                val now = SystemClock.elapsedRealtime()
                val game = game
                // Le temps ne compte que sur l'écran de jeu, hors pause.
                if (game != null && screen == Screen.GAME && !paused) {
                    val before = game.status
                    game.tick(now - last)
                    elapsedSeconds = game.elapsedMs / 1000
                    if (game.status != before) {
                        endFeedback(before)
                        checkEnd()
                        changed()
                    }
                }
                last = now
            }
        }
    }

    /** L'appli passe en arrière-plan : chrono arrêté, partie en pause et sauvegardée. */
    fun onBackground() {
        clock?.cancel()
        clock = null
        if (screen == Screen.GAME) pauseGame()
        saveGame()
    }

    // --- Résultats et sauvegarde ---

    /** Compte la partie dès qu'elle est terminée sans retour possible. */
    private fun checkEnd() {
        val game = game ?: return
        if (game.status != GameStatus.PLAYING && !game.canUndo) settle()
    }

    /**
     * Compte la partie en cours si ce n'est pas déjà fait : terminée, ou abandonnée après
     * au moins un coup (comptée perdue). Une partie non commencée n'est pas comptée.
     */
    private fun settle() {
        val game = game ?: return
        if (resultRecorded) return
        val moved = game.remainingTiles < game.board.size
        if (game.status == GameStatus.PLAYING && !moved) return
        resultRecorded = true

        val won = game.status == GameStatus.WON
        val stars = Stars.of(game)
        val before = stats.layout(game.config.layoutId, game.mode)
        stats = stats.record(
            GameResult(game.config.layoutId, game.mode, won, game.elapsedMs, stars, game.config.daily),
        )
        if (won) {
            winInfo = WinInfo(
                stars = stars,
                firstWin = before.wins == 0,
                newRecord = before.bestMs != null && game.elapsedMs < before.bestMs,
            )
        }
        saveStats()
        saveGame()
    }

    private fun restoreGame() {
        val saved = storage.game.read() ?: return
        val restored = runCatching {
            Game.restore(Board(repository.load(saved.config.layoutId)), saved)
        }.getOrNull()
        if (restored == null) {
            storage.game.delete()
            return
        }
        game = restored
        resultRecorded = false
        elapsedSeconds = restored.elapsedMs / 1000
        displayBar = restored.bar
        // Partie finie mais pas encore comptée (barre pleine puis appli fermée).
        if (restored.status != GameStatus.PLAYING) settle()
    }

    /** Sauvegarde la partie si elle peut encore être reprise ou comptée, sinon efface le fichier. */
    private fun saveGame() {
        val game = game
        val saved = if (game != null && !resultRecorded) game.toSaved() else null
        viewModelScope.launch(io) {
            if (saved != null) storage.game.write(saved) else storage.game.delete()
        }
    }

    private fun saveSettings() {
        val value = settings
        viewModelScope.launch(io) { storage.settings.write(value) }
    }

    private fun saveStats() {
        val value = stats
        viewModelScope.launch(io) { storage.stats.write(value) }
    }

    /** Termine immédiatement les animations en cours (nouvel appui, annulation…). */
    private fun finishAnimations() {
        vanish = null
        shake = null
        flight = null
        clearing = emptyList()
        pendingCleared = emptyList()
        displayBar = game?.bar.orEmpty()
    }

    private fun resetDisplay() {
        vanish = null
        shake = null
        hintTiles = emptyList()
        flight = null
        clearing = emptyList()
        pendingCleared = emptyList()
        displayBar = emptyList()
    }

    private fun changed() {
        version++
    }

    override fun onCleared() {
        sounds.release()
    }
}
