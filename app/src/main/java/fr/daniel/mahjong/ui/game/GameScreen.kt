package fr.daniel.mahjong.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.engine.Game
import kotlin.math.sin
import kotlin.random.Random
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.GameStatus
import fr.daniel.mahjong.ui.common.starsText
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.Night
import fr.daniel.mahjong.ui.theme.NightGlow
import fr.daniel.mahjong.ui.tiles.TileTheme
import fr.daniel.mahjong.ui.tiles.rememberTileTheme

private val TimeWarning = Color(0xFFE57373)
private const val FLIGHT_MS = 230
private val CompactPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)

/** Mémorise la position des cases de la barre (sans provoquer de recomposition). */
private class BarLayoutHolder {
    var layout: BarLayout? = null
}

@Composable
fun GameScreen(vm: GameViewModel) {
    val game = vm.game ?: return
    val version = vm.version
    val theme = rememberTileTheme(vm.themeData, vm.settings.highContrast)
    val view = LocalView.current
    LaunchedEffect(Unit) { vm.feedback.collect { view.vibrate(it) } }
    val barHolder = remember { BarLayoutHolder() }
    val boardView = remember(game) { BoardView() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(NightGlow, Night))),
    ) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            InfoBar(vm, game, boardView, version)
            if (vm.paused) {
                PausePanel(vm, Modifier.weight(1f).fillMaxWidth())
            } else BoardCanvas(
                game = game,
                version = version,
                hintTiles = vm.hintTiles,
                theme = theme,
                view = boardView,
                onTap = vm::tap,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                vanish = vm.vanish,
                shake = vm.shake,
                shuffleCount = vm.shuffleCount,
                onVanishDone = vm::onVanishDone,
                onShakeDone = vm::onShakeDone,
            )
            if (game.mode == GameMode.PAIRS && game.noMovesAvailable && game.status == GameStatus.PLAYING) {
                Text(
                    "Plus aucune paire possible : remélangez ou annulez.",
                    color = Gold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                )
            }
            if (game.mode == GameMode.TRIPLE && !vm.paused) {
                val flying = vm.flight
                ReserveBar(
                    capacity = game.barCapacity,
                    faces = vm.displayBar.map { game.faceAt(it) },
                    hiddenSlot = flying?.let { vm.displayBar.indexOf(it.tile) },
                    clearing = vm.clearing.map { vm.displayBar.indexOf(it) }.toSet(),
                    theme = theme,
                    onLayout = { barHolder.layout = it },
                    onClearDone = vm::onClearDone,
                    modifier = Modifier.fillMaxWidth().height(84.dp).padding(horizontal = 8.dp),
                )
            }
            if (!vm.paused) ActionBar(vm, game, version)
        }

        vm.flight?.let { flight ->
            val target = barHolder.layout?.slot(vm.displayBar.indexOf(flight.tile))
            FlyingTile(flight, target, theme, onLanded = { vm.onFlightLanded(flight.id) })
        }

        val ended = game.status != GameStatus.PLAYING && vm.animationsDone
        if (ended && game.status == GameStatus.WON) Petals()
        AnimatedVisibility(
            visible = ended,
            enter = fadeIn(tween(300)) + scaleIn(tween(350), initialScale = 0.8f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            EndCard(vm, game, Modifier)
        }
    }
}

/** Tuile qui vole du plateau jusqu'à sa case dans la barre. */
@Composable
private fun FlyingTile(flight: Flight, target: Rect?, theme: TileTheme, onLanded: () -> Unit) {
    val progress = remember(flight.id) { Animatable(0f) }
    LaunchedEffect(flight.id) {
        if (target != null) progress.animateTo(1f, tween(FLIGHT_MS, easing = FastOutSlowInEasing))
        onLanded()
    }
    if (target == null) return
    Canvas(Modifier.fillMaxSize()) {
        drawTileIn(lerp(flight.from, target, progress.value), flight.face, theme)
    }
}

@Composable
private fun InfoBar(
    vm: GameViewModel,
    game: Game,
    boardView: BoardView,
    @Suppress("UNUSED_PARAMETER") version: Int,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = vm::pauseGame,
                enabled = game.status == GameStatus.PLAYING && !vm.paused,
                contentPadding = CompactPadding,
            ) { Text("Pause", color = Gold) }
            if (boardView.isModified && !vm.paused) {
                // Cartouche compact : n'apparaît qu'après un zoom ou un déplacement manuel.
                FilledTonalButton(
                    onClick = boardView::recenter,
                    contentPadding = CompactPadding,
                    modifier = Modifier.height(32.dp),
                ) { Text("Recentrer", style = MaterialTheme.typography.labelMedium) }
            }
        }
        // Titre calé à droite, contre le chrono : il ne bouge pas quand « Recentrer » apparaît.
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.weight(1f).padding(start = 8.dp, end = 16.dp),
        ) {
            Text(
                vm.layoutName(),
                color = Ivory,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("${game.remainingTiles} tuiles", color = Ivory, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (game.config.showChrono) {
                Text(formatTime(vm.elapsedSeconds), color = Ivory, style = MaterialTheme.typography.titleMedium)
            }
            game.timeLimitMs?.let { limit ->
                val left = maxOf(0L, limit / 1000 - vm.elapsedSeconds)
                Text(
                    "Reste ${formatTime(left)}",
                    color = if (left <= 30) TimeWarning else Gold,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ActionBar(vm: GameViewModel, game: Game, @Suppress("UNUSED_PARAMETER") version: Int) {
    Row(
        Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        FilledTonalButton(onClick = vm::undo, enabled = game.canUndo) {
            Text("Annuler" + counter(game.undosLeft))
        }
        FilledTonalButton(
            onClick = vm::hint,
            enabled = game.status == GameStatus.PLAYING && game.hintsLeft != 0,
        ) { Text("Indice" + counter(game.hintsLeft)) }
        FilledTonalButton(onClick = vm::shuffle, enabled = game.canShuffle) {
            Text("Mélanger" + counter(game.shufflesLeft))
        }
    }
}

@Composable
private fun EndCard(vm: GameViewModel, game: Game, modifier: Modifier) {
    val title = when (game.status) {
        GameStatus.WON -> "Bravo !"
        GameStatus.LOST_TIME -> "Temps écoulé"
        GameStatus.LOST_BAR_FULL -> "Barre pleine"
        GameStatus.LOST_NO_MOVES -> "Plus aucun coup"
        GameStatus.PLAYING -> return
    }
    Card(modifier.padding(32.dp)) {
        Column(
            Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            if (game.config.daily != null) Text("Défi du jour", color = Gold)
            Text("Temps : ${formatTime(vm.elapsedSeconds)}")
            vm.winInfo?.let { win ->
                Text(starsText(win.stars), color = Gold, style = MaterialTheme.typography.headlineMedium)
                when {
                    win.newRecord -> Text("Nouveau record sur ce plateau !", color = Gold)
                    win.firstWin -> Text("Premier succès sur ce plateau", color = Gold)
                }
            }
            if (game.canUndo) {
                OutlinedButton(onClick = vm::undo) { Text("Annuler le dernier coup") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = vm::replay) { Text("Rejouer") }
                if (game.config.daily == null && vm.layouts.size > 1) {
                    Button(onClick = vm::playNext) { Text("Suivant") }
                }
            }
            TextButton(onClick = vm::home) { Text("Menu") }
        }
    }
}

/** Remplace le plateau pendant la pause (les tuiles restent cachées). */
@Composable
private fun PausePanel(vm: GameViewModel, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Pause", style = MaterialTheme.typography.headlineMedium, color = Ivory)
            Button(onClick = vm::resumePlay, modifier = Modifier.height(52.dp)) {
                Text("Reprendre", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(onClick = vm::home) { Text("Menu") }
        }
    }
}

/** Pétales de prunier qui tombent après une victoire. */
@Composable
private fun Petals() {
    val petals = remember {
        val rng = Random(11)
        List(36) { Petal(rng.nextFloat(), rng.nextFloat(), 0.6f + rng.nextFloat() * 0.8f, rng.nextFloat() * 6.28f) }
    }
    val time by rememberInfiniteTransition(label = "pétales").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
        label = "pétales",
    )
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension * 0.012f
        for (p in petals) {
            val t = (time * p.speed + p.start) % 1f
            val y = -r * 2 + t * (size.height + r * 4)
            val x = p.x * size.width + sin(t * 9f + p.phase) * r * 3
            val color = if (p.phase > 3.14f) PetalPink else PetalWhite
            drawOval(color, Offset(x - r, y - r * 0.7f), Size(r * 2, r * 1.4f))
        }
    }
}

private data class Petal(val x: Float, val start: Float, val speed: Float, val phase: Float)

private val PetalPink = Color(0xFFF4B6C8)
private val PetalWhite = Color(0xFFFBEFF2)

private fun counter(left: Int?): String = if (left == null) "" else " ($left)"

fun formatTime(seconds: Long): String = "%02d:%02d".format(seconds / 60, seconds % 60)
