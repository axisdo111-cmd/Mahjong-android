package fr.daniel.mahjong.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.common.Hint
import fr.daniel.mahjong.ui.common.Section
import fr.daniel.mahjong.ui.common.SubScreen
import fr.daniel.mahjong.ui.common.SwitchRow
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.TileSize
import fr.daniel.mahjong.ui.game.drawTileIn
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.tiles.rememberTileTheme

/** Réglages de l'appli : thème des tuiles, sons, vibrations, fort contraste, licences. */
@Composable
fun SettingsScreen(vm: GameViewModel) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }

    SubScreen("Réglages", onBack = vm::back) {
        Section("Thème des tuiles")
        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.themes, key = { it.id }) { theme ->
                FilterChip(
                    selected = vm.settings.themeId == theme.id,
                    onClick = { vm.selectTheme(theme.id) },
                    label = { Text(theme.name) },
                )
            }
        }
        ThemePreview(vm)

        val settings = vm.settings
        Section("Jeu")
        SwitchRow("Sons", settings.sound) { vm.updateSettings(settings.copy(sound = it)) }
        SwitchRow("Vibrations", settings.haptics) { vm.updateSettings(settings.copy(haptics = it)) }
        SwitchRow("Fort contraste", settings.highContrast) { vm.updateSettings(settings.copy(highContrast = it)) }
        Hint("Fort contraste : tuiles bloquées plus sombres, liseré blanc autour des tuiles jouables, contours plus épais.")
        Hint("Les vibrations suivent aussi le réglage « retour tactile » d'Android.")

        Section("À propos")
        Hint("Toutes les parties sont gagnables : les tuiles sont distribuées à partir d'une solution.")
        OutlinedButton(onClick = { showLicenses = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Licences")
        }
    }

    if (showLicenses) LicensesDialog(onDismiss = { showLicenses = false })
}

/** Quelques tuiles dessinées avec le thème choisi. */
@Composable
private fun ThemePreview(vm: GameViewModel) {
    val theme = rememberTileTheme(vm.themeData, vm.settings.highContrast)
    val faces = remember {
        listOf(
            TileFaces.face(Suit.DOTS, 5), TileFaces.face(Suit.BAMBOO, 1), TileFaces.face(Suit.CHARACTERS, 3),
            TileFaces.face(Suit.WIND, 1), TileFaces.face(Suit.DRAGON, 1), TileFaces.face(Suit.FLOWER, 2),
        )
    }
    Box(Modifier.fillMaxWidth().height(86.dp), contentAlignment = Alignment.Center) {
        if (vm.themeLoading) {
            CircularProgressIndicator(color = Gold)
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val h = size.height
                val w = h * TileSize.BODY_WIDTH / TileSize.BODY_HEIGHT
                val gap = w * 0.12f
                val total = faces.size * w + (faces.size - 1) * gap
                val left = (size.width - total) / 2
                faces.forEachIndexed { i, face ->
                    drawTileIn(Rect(Offset(left + i * (w + gap), 0f), Size(w, h)), face, theme)
                }
            }
        }
    }
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ofl = remember {
        runCatching {
            context.assets.open("licenses/OFL-NotoSerifCJK.txt").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Licences") },
        text = {
            Text(
                "Police Noto Serif CJK (caractères chinois des tuiles) : SIL Open Font License 1.1.\n\n" +
                    "Bibliothèques AndroidX, Jetpack Compose, Kotlin et kotlinx.serialization : " +
                    "Apache License 2.0.\n\n" + ofl,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}
