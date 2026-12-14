package fr.daniel.mahjong.ui.layouts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.Layout
import fr.daniel.mahjong.ui.common.SubScreen
import fr.daniel.mahjong.ui.common.starsText
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.LayoutChoice
import fr.daniel.mahjong.ui.game.LayoutSize
import fr.daniel.mahjong.ui.game.TileGeometry
import fr.daniel.mahjong.ui.game.formatTime
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.JadeDark
import fr.daniel.mahjong.ui.theme.Night

/** Choix du plateau : vignettes, filtre par taille, étoiles et meilleur temps (mode choisi). */
@Composable
fun LayoutsScreen(vm: GameViewModel) {
    var filter by rememberSaveable { mutableStateOf<LayoutSize?>(null) }
    val mode = vm.settings.mode
    val shown = vm.layouts.filter { filter == null || it.size == filter }

    SubScreen("Plateaux", onBack = vm::back, scrollable = false) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(filter == null, onClick = { filter = null }, label = { Text("Tous") }) }
            items(LayoutSize.entries) { size ->
                val count = vm.layouts.count { it.size == size }
                FilterChip(filter == size, onClick = { filter = size }, label = { Text("${size.label} ($count)") })
            }
        }
        Text(
            "Étoiles et records en mode ${if (mode == GameMode.PAIRS) "paires" else "triple"}",
            style = MaterialTheme.typography.bodySmall,
            color = Ivory,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (filter == null) {
                item(span = { GridItemSpan(2) }) {
                    SurpriseCard(selected = vm.settings.layoutId == null, onClick = { vm.chooseLayout(null) })
                }
            }
            items(shown, key = { it.id }) { choice ->
                LayoutCard(
                    choice = choice,
                    selected = vm.settings.layoutId == choice.id,
                    stars = vm.stats.layout(choice.id, mode).stars,
                    bestMs = vm.stats.layout(choice.id, mode).bestMs,
                    onClick = { vm.chooseLayout(choice.id) },
                )
            }
        }
    }
}

private fun Modifier.selectedBorder(selected: Boolean) =
    if (selected) border(2.dp, Gold, RoundedCornerShape(12.dp)) else this

@Composable
private fun SurpriseCard(selected: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().selectedBorder(selected).clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp)) {
            Text("Surprise", style = MaterialTheme.typography.titleMedium)
            Text("Un plateau tiré au sort à chaque partie", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LayoutCard(choice: LayoutChoice, selected: Boolean, stars: Int, bestMs: Long?, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().selectedBorder(selected).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.8f)) { Thumbnail(choice.layout) }
            Text(
                choice.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text("${choice.tileCount} tuiles", style = MaterialTheme.typography.bodySmall)
            Text(
                starsText(stars) + (bestMs?.let { "  ${formatTime(it / 1000)}" } ?: ""),
                color = Gold,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Silhouette du plateau : les tuiles vues de dessus, plus claires en hauteur. */
@Composable
private fun Thumbnail(layout: Layout) {
    val geometry = remember(layout) { TileGeometry(layout.positions) }
    val maxZ = remember(layout) { layout.positions.maxOfOrNull { it.z } ?: 0 }
    Canvas(Modifier.fillMaxSize()) {
        val bounds = geometry.bounds { true } ?: return@Canvas
        val scale = minOf(size.width / bounds.width, size.height / bounds.height)
        val dx = (size.width - bounds.width * scale) / 2 - bounds.left * scale
        val dy = (size.height - bounds.height * scale) / 2 - bounds.top * scale
        val radius = CornerRadius(6f * scale)
        for (i in geometry.drawOrder) {
            val f = geometry.face(i)
            val topLeft = Offset(f.left * scale + dx, f.top * scale + dy)
            val tile = Size(f.width * scale, f.height * scale)
            val height = if (maxZ == 0) 1f else layout.positions[i].z.toFloat() / maxZ
            drawRoundRect(lerp(JadeDark, Ivory, 0.35f + 0.65f * height), topLeft, tile, radius)
            drawRoundRect(Night, topLeft, tile, radius, style = Stroke(width = maxOf(1f, 4f * scale)))
        }
    }
}
