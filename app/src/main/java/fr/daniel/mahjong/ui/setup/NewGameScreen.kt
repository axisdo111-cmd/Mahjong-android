package fr.daniel.mahjong.ui.setup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.engine.Difficulty
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.ui.common.Hint
import fr.daniel.mahjong.ui.common.Section
import fr.daniel.mahjong.ui.common.SubScreen
import fr.daniel.mahjong.ui.common.SwitchRow
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.Screen
import fr.daniel.mahjong.ui.game.formatTime

fun Difficulty.label() = when (this) {
    Difficulty.FACILE -> "Facile"
    Difficulty.NORMAL -> "Normal"
    Difficulty.DIFFICILE -> "Difficile"
    Difficulty.EXPERT -> "Expert"
}

private fun secondsText(seconds: Double): String =
    (if (seconds % 1.0 == 0.0) seconds.toInt().toString() else seconds.toString().replace('.', ',')) + " s"

private fun limitText(limit: Int?) = limit?.toString() ?: "illimité"

private fun Difficulty.summary(mode: GameMode): String = buildString {
    append("Remélanges : ${limitText(shuffles)} · Indices : ${limitText(hints)} · Annuler : ${limitText(undos)}")
    if (mode == GameMode.TRIPLE) append("\nBarre de réserve : $barSize cases")
}

/** Réglages de partie : mode, difficulté, temps et plateau. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameScreen(vm: GameViewModel) {
    val settings = vm.settings
    SubScreen("Nouvelle partie", onBack = vm::back) {
        Button(
            onClick = vm::startNewGame,
            enabled = !vm.themeLoading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Jouer", style = MaterialTheme.typography.titleMedium) }

        Section("Plateau")
        val chosen = vm.layouts.firstOrNull { it.id == settings.layoutId }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(chosen?.name ?: "Surprise", style = MaterialTheme.typography.titleMedium)
                    Text(
                        chosen?.let { "${it.tileCount} tuiles" } ?: "Tiré au sort parmi ${vm.layouts.size} plateaux",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedButton(onClick = { vm.navigate(Screen.LAYOUTS) }) { Text("Choisir") }
            }
        }

        Section("Mode de jeu")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val modes = listOf(GameMode.PAIRS to "Paires", GameMode.TRIPLE to "Triple")
            modes.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = settings.mode == mode,
                    onClick = { vm.updateSettings(settings.copy(mode = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) { Text(label) }
            }
        }
        Hint(
            if (settings.mode == GameMode.PAIRS) "Touchez deux tuiles libres identiques pour les retirer."
            else "Les tuiles touchées vont dans la barre ; trois identiques disparaissent. Barre pleine = perdu.",
        )

        Section("Difficulté")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Difficulty.entries.forEachIndexed { i, d ->
                SegmentedButton(
                    selected = settings.difficulty == d,
                    onClick = { vm.updateSettings(settings.copy(difficulty = d)) },
                    shape = SegmentedButtonDefaults.itemShape(i, Difficulty.entries.size),
                ) { Text(d.label(), maxLines = 1) }
            }
        }
        Hint(settings.difficulty.summary(settings.mode))

        Section("Temps")
        SwitchRow("Afficher le chrono", settings.showChrono) {
            vm.updateSettings(settings.copy(showChrono = it))
        }
        SwitchRow("Temps limité", settings.timeLimit) {
            vm.updateSettings(settings.copy(timeLimit = it))
        }
        if (settings.timeLimit) {
            Hint(
                if (chosen == null) "Durée selon le plateau tiré au sort " +
                    "(${secondsText(settings.difficulty.secondsPerTile)} par tuile)."
                else "Durée : ${formatTime((chosen.tileCount * settings.difficulty.secondsPerTile).toLong())}",
            )
        }
    }
}
