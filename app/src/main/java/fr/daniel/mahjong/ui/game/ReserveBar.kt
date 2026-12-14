package fr.daniel.mahjong.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.Night
import fr.daniel.mahjong.ui.theme.Slate

private val DangerColor = Color(0xFFE57373)
private const val CLEAR_MS = 220

/** Position des cases de la barre, en coordonnées de la fenêtre. */
class BarLayout(private val slots: List<Rect>) {
    fun slot(index: Int): Rect? = slots.getOrNull(index)
}

/** Calcule les cases : [capacity] tuiles côte à côte, centrées, aussi grandes que possible. */
fun barSlots(size: IntSize, capacity: Int, origin: Offset = Offset.Zero): List<Rect> {
    val gap = size.width * 0.012f
    val byHeight = size.height * 0.86f * TileSize.BODY_WIDTH / TileSize.BODY_HEIGHT
    val byWidth = (size.width - gap * (capacity + 1)) / capacity
    val w = minOf(byHeight, byWidth)
    val h = w * TileSize.BODY_HEIGHT / TileSize.BODY_WIDTH
    val total = capacity * w + (capacity - 1) * gap
    val left = (size.width - total) / 2
    val top = (size.height - h) / 2
    return List(capacity) { i -> Rect(Offset(left + i * (w + gap), top), Size(w, h)).translate(origin) }
}

/**
 * Barre de réserve du mode triple. [faces] : faces affichées dans l'ordre ; la case
 * [hiddenSlot] est réservée à la tuile en vol ; [clearing] : cases qui disparaissent.
 */
@Composable
fun ReserveBar(
    capacity: Int,
    faces: List<Int>,
    hiddenSlot: Int?,
    clearing: Set<Int>,
    labels: List<TextLayoutResult>,
    onLayout: (BarLayout) -> Unit,
    onClearDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val vanish = remember { Animatable(1f) }

    LaunchedEffect(clearing) {
        if (clearing.isEmpty()) return@LaunchedEffect
        vanish.snapTo(1f)
        vanish.animateTo(0f, tween(CLEAR_MS))
        onClearDone()
    }

    Canvas(
        modifier.onGloballyPositioned {
            size = it.size
            onLayout(BarLayout(barSlots(it.size, capacity, it.positionInRoot())))
        },
    ) {
        if (size == IntSize.Zero) return@Canvas
        val slots = barSlots(size, capacity)
        val danger = faces.size >= capacity - 1
        slots.forEach { r ->
            drawRoundRect(Night.copy(alpha = 0.5f), r.topLeft, r.size, CornerRadius(10f))
            drawRoundRect(
                if (danger) DangerColor else Slate, r.topLeft, r.size, CornerRadius(10f),
                style = Stroke(if (danger) 4f else 2f),
            )
        }
        faces.forEachIndexed { i, face ->
            if (i == hiddenSlot || i >= slots.size) return@forEachIndexed
            val scale = if (i in clearing) vanish.value else 1f
            if (scale > 0f) drawTileIn(slots[i], labels[face], scale)
        }
        if (clearing.isNotEmpty()) {
            // Éclat doré sur le groupe qui disparaît.
            clearing.mapNotNull { slots.getOrNull(it) }.forEach { r ->
                drawRoundRect(Gold.copy(alpha = vanish.value * 0.6f), r.topLeft, r.size, CornerRadius(10f), style = Stroke(6f))
            }
        }
    }
}
