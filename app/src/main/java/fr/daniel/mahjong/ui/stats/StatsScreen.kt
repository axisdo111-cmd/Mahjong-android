package fr.daniel.mahjong.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.data.ModeStats
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.ui.common.SubScreen
import fr.daniel.mahjong.ui.common.starsText
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.formatTime
import fr.daniel.mahjong.ui.theme.Gold
import java.time.LocalDate

@Composable
fun StatsScreen(vm: GameViewModel) {
    val stats = vm.stats
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    SubScreen("Statistiques", onBack = vm::back) {
        ModeCard("Paires", stats.mode(GameMode.PAIRS), stats.dailyCount(GameMode.PAIRS))
        ModeCard("Triple", stats.mode(GameMode.TRIPLE), stats.dailyCount(GameMode.TRIPLE))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Défi du jour", style = MaterialTheme.typography.titleMedium)
                Line("Série de jours réussis", stats.dailyStreak(LocalDate.now()).toString())
                Line("Défis réussis", stats.dailyWins.size.toString())
            }
        }

        val records = vm.layouts.flatMap { choice ->
            GameMode.entries.map { mode -> Triple(choice, mode, stats.layout(choice.id, mode)) }
        }.filter { it.third.wins > 0 }
        if (records.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Records par plateau", style = MaterialTheme.typography.titleMedium)
                    records.forEach { (choice, mode, rec) ->
                        val modeName = if (mode == GameMode.PAIRS) "paires" else "triple"
                        Line(
                            "${choice.name} ($modeName)",
                            "${starsText(rec.stars)}  ${rec.bestMs?.let { formatTime(it / 1000) } ?: "–"}",
                        )
                    }
                }
            }
        }

        Text(
            "★ victoire · ★ sans indice, remélange ni annulation · ★ en moins de 5 s par tuile",
            style = MaterialTheme.typography.bodySmall,
            color = Gold,
        )
        OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Remettre à zéro")
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Remettre à zéro ?") },
            text = { Text("Toutes les statistiques, étoiles et records seront effacés.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetStats()
                    confirmReset = false
                }) { Text("Effacer") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun ModeCard(title: String, stats: ModeStats, dailyWins: Int) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Mode $title", style = MaterialTheme.typography.titleMedium)
            Line("Parties", stats.played.toString())
            Line("Victoires", "${stats.won} (${stats.winRate} %)")
            Line("Série en cours", stats.currentStreak.toString())
            Line("Meilleure série", stats.bestStreak.toString())
            Line("Temps moyen d'une victoire", stats.averageWinMs?.let { formatTime(it / 1000) } ?: "–")
            Line("Défis du jour réussis", dailyWins.toString())
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
