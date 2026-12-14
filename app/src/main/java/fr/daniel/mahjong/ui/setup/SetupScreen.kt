package fr.daniel.mahjong.ui.setup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.R
import fr.daniel.mahjong.engine.Difficulty
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.TileSize
import fr.daniel.mahjong.ui.game.drawTileIn
import fr.daniel.mahjong.ui.game.formatTime
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.IvoryShade
import fr.daniel.mahjong.ui.theme.Night
import fr.daniel.mahjong.ui.theme.NightGlow
import fr.daniel.mahjong.ui.tiles.rememberTileTheme

private fun Difficulty.label() = when (this) {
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

/** Écran d'accueil : choix du mode, de la difficulté, du temps et du plateau. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(vm: GameViewModel) {
    val settings = vm.settings

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(NightGlow, Night)))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(
            painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(150.dp).clip(RoundedCornerShape(28.dp)),
        )
        Text("Mahjong", style = MaterialTheme.typography.headlineLarge, color = Gold)
        Button(
            onClick = vm::startGame,
            enabled = !vm.themeLoading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text("Jouer", style = MaterialTheme.typography.titleMedium)
        }
        if (vm.canResume) {
            OutlinedButton(onClick = vm::resumeGame, modifier = Modifier.fillMaxWidth()) {
                Text("Reprendre la partie en cours")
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
            val chosen = vm.layouts.firstOrNull { it.id == settings.layoutId }
            Hint(
                if (chosen == null) "Durée selon le plateau tiré au sort " +
                    "(${secondsText(settings.difficulty.secondsPerTile)} par tuile)."
                else "Durée : ${formatTime((chosen.tileCount * settings.difficulty.secondsPerTile).toLong())}",
            )
        }

        Section("Thème des tuiles")
        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.themes, key = { it.id }) { theme ->
                FilterChip(
                    selected = settings.themeId == theme.id,
                    onClick = { vm.selectTheme(theme.id) },
                    label = { Text(theme.name) },
                )
            }
        }
        ThemePreview(vm)

        Section("Plateau")
        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = settings.layoutId == null,
                    onClick = { vm.updateSettings(settings.copy(layoutId = null)) },
                    label = { Text("Surprise") },
                )
            }
            items(vm.layouts, key = { it.id }) { layout ->
                FilterChip(
                    selected = settings.layoutId == layout.id,
                    onClick = { vm.updateSettings(settings.copy(layoutId = layout.id)) },
                    label = { Text("${layout.name} (${layout.tileCount})") },
                )
            }
        }

    }
}

/** Quelques tuiles dessinées avec le thème choisi. */
@Composable
private fun ThemePreview(vm: GameViewModel) {
    val theme = rememberTileTheme(vm.themeData)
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
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = Ivory,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = IvoryShade, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ivory, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
