package fr.daniel.mahjong.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Stable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import fr.daniel.mahjong.engine.Game
import kotlinx.coroutines.launch

private const val CAMERA_MS = 600
private const val MAX_USER_ZOOM = 4f

/** Au plus près, une tuile occupe environ 1/3 de la largeur de l'écran. */
private const val MIN_TILES_ACROSS = 3.2f

/** Zoom et déplacement manuels (à deux doigts), partagés avec la barre du haut. */
@Stable
class BoardView {
    var userZoom by mutableFloatStateOf(1f)
    var userPan by mutableStateOf(Offset.Zero)

    /** Vrai si le joueur a zoomé ou déplacé le plateau à la main. */
    val isModified: Boolean get() = userZoom != 1f || userPan != Offset.Zero

    /** Revient au cadrage automatique. */
    fun recenter() {
        userZoom = 1f
        userPan = Offset.Zero
    }
}

/**
 * Plateau dessiné en 3D simplifiée. Après chaque coup, la caméra se recentre et zoome
 * sur les tuiles restantes. Zoom manuel à deux doigts, mémorisé dans [view].
 *
 * [onTap] reçoit la tuile touchée et son rectangle à l'écran (coordonnées de la fenêtre).
 */
@Composable
fun BoardCanvas(
    game: Game,
    version: Int,
    hintTiles: List<Int>,
    labels: List<TextLayoutResult>,
    view: BoardView,
    onTap: (Int, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = remember(game) {
        TileGeometry(game.board.positions, TileSize.WIDTH, TileSize.HEIGHT, TileSize.LAYER_SHIFT, TileSize.THICKNESS)
    }
    val free = remember(game, version) { game.freeTiles() }
    val target = remember(game, version) { geometry.bounds { game.isPresent(it) } }

    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var originInRoot by remember { mutableStateOf(Offset.Zero) }
    val camX = remember(game) { Animatable(0f) }
    val camY = remember(game) { Animatable(0f) }
    val camScale = remember(game) { Animatable(1f) }
    var cameraReady by remember(game) { mutableStateOf(false) }

    LaunchedEffect(target, viewSize) {
        val t = target ?: return@LaunchedEffect
        if (viewSize == IntSize.Zero) return@LaunchedEffect
        val fit = minOf(viewSize.width / t.width, viewSize.height / t.height) * 0.94f
        val maxScale = viewSize.width / (geometry.tileWidth * MIN_TILES_ACROSS)
        val scale = minOf(fit, maxScale)
        if (!cameraReady) {
            camX.snapTo(t.centerX)
            camY.snapTo(t.centerY)
            camScale.snapTo(scale)
            cameraReady = true
        } else {
            val spec = tween<Float>(CAMERA_MS, easing = FastOutSlowInEasing)
            launch { camX.animateTo(t.centerX, spec) }
            launch { camY.animateTo(t.centerY, spec) }
            launch { camScale.animateTo(scale, spec) }
        }
    }

    Canvas(
        modifier
            .onGloballyPositioned {
                viewSize = it.size
                originInRoot = it.positionInRoot()
            }
            .pointerInput(game) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val old = view.userZoom
                    val new = (old * zoom).coerceIn(1f, MAX_USER_ZOOM)
                    val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
                    // Zoom centré sur les doigts : le point sous les doigts reste immobile.
                    view.userPan = fromCenter - (fromCenter - view.userPan) * (new / old) + pan
                    view.userZoom = new
                }
            }
            .pointerInput(game) {
                detectTapGestures { pos ->
                    val s = camScale.value * view.userZoom
                    val tx = size.width / 2f + view.userPan.x - camX.value * s
                    val ty = size.height / 2f + view.userPan.y - camY.value * s
                    val index = geometry.hitTest((pos.x - tx) / s, (pos.y - ty) / s) { game.isPresent(it) }
                        ?: return@detectTapGestures
                    val b = geometry.body(index)
                    val rect = Rect(tx + b.left * s, ty + b.top * s, tx + b.right * s, ty + b.bottom * s)
                    onTap(index, rect.translate(originInRoot))
                }
            },
    ) {
        if (!cameraReady) return@Canvas
        val s = camScale.value * view.userZoom
        withTransform({
            translate(
                size.width / 2f + view.userPan.x - camX.value * s,
                size.height / 2f + view.userPan.y - camY.value * s,
            )
            scale(s, s, pivot = Offset.Zero)
        }) {
            for (i in geometry.drawOrder) {
                if (!game.isPresent(i)) continue
                drawTile(
                    geometry.face(i), geometry.body(i), labels[game.faceAt(i)],
                    free = free[i], selected = game.selected == i, hinted = i in hintTiles,
                )
            }
        }
    }
}
