package fr.daniel.mahjong.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.R
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.ui.common.Backdrop
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.Screen
import fr.daniel.mahjong.ui.game.formatTime
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.IvoryShade

private val ButtonModifier = Modifier.fillMaxWidth().height(52.dp)

/** Accueil : Continuer, Nouvelle partie, Défi du jour, Plateaux, Statistiques, Réglages. */
@Composable
fun HomeScreen(vm: GameViewModel) {
    Backdrop {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(170.dp).clip(RoundedCornerShape(32.dp)),
            )
            Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineLarge, color = Gold)
            Spacer(Modifier.height(8.dp))

            val game = vm.game
            if (vm.canResume && game != null) {
                Button(onClick = vm::resumeGame, modifier = ButtonModifier) {
                    Text("Continuer", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    // Le mode est rappelé : la bascule Paires / Triple ci-dessous ne change pas la partie en cours.
                    "${game.board.layout.name} · ${if (game.mode == GameMode.TRIPLE) "Triple" else "Paires"} · " +
                        "${game.remainingTiles} tuiles · ${formatTime(vm.elapsedSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryShade,
                )
            }
            val newGame = @Composable { Text("Nouvelle partie", style = MaterialTheme.typography.titleMedium) }
            if (vm.canResume) {
                FilledTonalButton(onClick = { vm.navigate(Screen.NEW_GAME) }, modifier = ButtonModifier) { newGame() }
            } else {
                Button(onClick = { vm.navigate(Screen.NEW_GAME) }, modifier = ButtonModifier) { newGame() }
            }

            Spacer(Modifier.height(4.dp))
            DailyChallenge(vm)
            Spacer(Modifier.height(4.dp))

            OutlinedButton(onClick = { vm.navigate(Screen.LAYOUTS) }, modifier = ButtonModifier) { Text("Plateaux") }
            OutlinedButton(onClick = { vm.navigate(Screen.STATS) }, modifier = ButtonModifier) { Text("Statistiques") }
            OutlinedButton(onClick = { vm.navigate(Screen.SETTINGS) }, modifier = ButtonModifier) { Text("Réglages") }
        }
    }
}

/** Défi du jour, dans le mode choisi ici (le même mode sert aux nouvelles parties). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyChallenge(vm: GameViewModel) {
    val mode = vm.settings.mode
    val done = vm.stats.dailyWon(vm.today(), mode)
    FilledTonalButton(onClick = vm::startDaily, enabled = !vm.themeLoading, modifier = ButtonModifier) {
        Text("Défi du jour" + if (done) " ✓" else "", style = MaterialTheme.typography.titleMedium)
    }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val modes = listOf(GameMode.PAIRS to "Paires", GameMode.TRIPLE to "Triple")
        modes.forEachIndexed { i, (m, label) ->
            SegmentedButton(
                selected = mode == m,
                onClick = { vm.updateSettings(vm.settings.copy(mode = m)) },
                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
            ) { Text(label + if (vm.stats.dailyWon(vm.today(), m)) " ✓" else "") }
        }
    }
    Text(
        "Mode du défi du jour et des nouvelles parties · défi : même plateau et même mélange " +
            "pour tous ce jour-là, difficulté normale",
        style = MaterialTheme.typography.bodySmall,
        color = IvoryShade,
    )
}
