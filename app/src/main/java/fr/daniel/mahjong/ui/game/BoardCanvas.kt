package fr.daniel.mahjong.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import fr.daniel.mahjong.engine.Game
import fr.daniel.mahjong.ui.tiles.TileTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val CAMERA_MS = 600
private const val VANISH_MS = 260
private const val SHAKE_MS = 320
private const val FLIP_MS = 480

/** Soulèvement de la tuile sélectionnée, en coordonnées « monde ». */
private const val LIFT = 8f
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
    theme: TileTheme,
    view: BoardView,
    onTap: (Int, Rect) -> Unit,
    modifier: Modifier = Modifier,
    vanish: Vanish? = null,
    shake: Shake? = null,
    shuffleCount: Int = 0,
    onVanishDone: (Int) -> Unit = {},
    onShakeDone: (Int) -> Unit = {},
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

    // Paire retirée : elle grossit légèrement en s'effaçant.
    val vanishProgress = remember { Animatable(1f) }
    LaunchedEffect(vanish?.id) {
        val v = vanish ?: return@LaunchedEffect
        vanishProgress.snapTo(0f)
        vanishProgress.animateTo(1f, tween(VANISH_MS))
        onVanishDone(v.id)
    }
    // Tuile bloquée touchée : elle tremble.
    val shakeProgress = remember { Animatable(1f) }
    LaunchedEffect(shake?.id) {
        val sh = shake ?: return@LaunchedEffect
        shakeProgress.snapTo(0f)
        shakeProgress.animateTo(1f, tween(SHAKE_MS))
        onShakeDone(sh.id)
    }
    // Remélange : les tuiles se retournent.
    val flip = remember(game) { Animatable(1f) }
    LaunchedEffect(shuffleCount) {
        if (shuffleCount == 0) return@LaunchedEffect
        flip.snapTo(0f)
        flip.animateTo(1f, tween(FLIP_MS, easing = FastOutSlowInEasing))
    }
    // Indice : le contour pulse.
    val hintAlpha by rememberInfiniteTransition(label = "indice").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "indice",
    )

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
            val vanishing = vanish?.tiles.orEmpty()
            val flipScale = abs(cos(PI * flip.value)).toFloat()
            for (i in geometry.drawOrder) {
                val leaving = i in vanishing
                if (!game.isPresent(i) && !leaving) continue
                val face = geometry.face(i)
                val selected = game.selected == i
                var dx = if (selected) -LIFT else 0f
                val dy = if (selected) -LIFT else 0f
                if (shake?.tile == i) {
                    val p = shakeProgress.value
                    dx += (sin(p * PI * 6) * 9 * (1 - p)).toFloat()
                }
                val grow = if (leaving) 1f + 0.25f * vanishProgress.value else 1f
                withTransform({
                    translate(dx, dy)
                    scale(grow * flipScale, grow, pivot = Offset(face.centerX, face.centerY))
                }) {
                    val draw = {
                        drawTile(
                            face, geometry.body(i), game.faceAt(i), theme,
                            free = free[i] || leaving, selected = selected, hinted = i in hintTiles,
                            hintAlpha = hintAlpha,
                        )
                    }
                    if (leaving) {
                        val b = geometry.body(i)
                        val canvas = drawContext.canvas
                        canvas.saveLayer(
                            Rect(b.left - 12f, b.top - 12f, b.right + 12f, b.bottom + 12f),
                            Paint().apply { alpha = 1f - vanishProgress.value },
                        )
                        draw()
                        canvas.restore()
                    } else {
                        draw()
                    }
                }
            }
        }
    }
}
