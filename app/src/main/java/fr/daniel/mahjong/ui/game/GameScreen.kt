package fr.daniel.mahjong.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.engine.GameStatus

private val FeltTop = Color(0xFF1B5E45)
private val FeltBottom = Color(0xFF0B2E22)

@Composable
fun GameScreen(vm: GameViewModel) {
    val game = vm.game
    val version = vm.version

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FeltTop, FeltBottom))),
    ) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            InfoBar(vm, version)
            BoardCanvas(
                game = game,
                version = version,
                hintTiles = vm.hintTiles,
                onTap = vm::tap,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            if (game.noMovesAvailable && game.status == GameStatus.PLAYING) {
                Text(
                    "Plus aucune paire possible : remélangez ou annulez.",
                    color = Color(0xFFFFE082),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                )
            }
            ActionBar(vm, version)
        }

        if (game.status != GameStatus.PLAYING) {
            EndCard(vm, Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun InfoBar(vm: GameViewModel, @Suppress("UNUSED_PARAMETER") version: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(vm.layoutName(), color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text("${vm.game.remainingTiles} tuiles", color = Color.White)
        if (vm.game.config.showChrono) {
            Text(formatTime(vm.elapsedSeconds), color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = vm::newGame) { Text("Nouvelle", color = Color(0xFFFFE082)) }
    }
}

@Composable
private fun ActionBar(vm: GameViewModel, @Suppress("UNUSED_PARAMETER") version: Int) {
    val game = vm.game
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
private fun EndCard(vm: GameViewModel, modifier: Modifier) {
    val title = when (vm.game.status) {
        GameStatus.WON -> "Bravo !"
        GameStatus.LOST_TIME -> "Temps écoulé"
        GameStatus.LOST_BAR_FULL -> "Barre pleine"
        GameStatus.LOST_NO_MOVES -> "Plus aucun coup"
        GameStatus.PLAYING -> return
    }
    Card(modifier.padding(32.dp)) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text("Temps : ${formatTime(vm.elapsedSeconds)}", Modifier.padding(vertical = 12.dp))
            Button(onClick = vm::newGame) { Text("Nouvelle partie") }
        }
    }
}

private fun counter(left: Int?): String = if (left == null) "" else " ($left)"

private fun formatTime(seconds: Long): String = "%02d:%02d".format(seconds / 60, seconds % 60)
