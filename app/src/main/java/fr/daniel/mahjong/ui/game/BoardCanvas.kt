package fr.daniel.mahjong.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.engine.Game
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.GoldBright
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.Jade
import fr.daniel.mahjong.ui.theme.JadeLight
import fr.daniel.mahjong.ui.theme.Night
import kotlinx.coroutines.launch

// Tuiles aux couleurs du logo : corps jade, filet or, face ivoire.
private val TileFaceColor = Ivory
private val TileSideColor = Jade
private val TileEdgeColor = Gold
private val ShadowColor = Color.Black.copy(alpha = 0.35f)
private val BlockedOverlay = Night.copy(alpha = 0.55f)
private val SelectedColor = GoldBright
private val HintColor = JadeLight

private const val CAMERA_MS = 600
private const val MAX_USER_ZOOM = 4f

/** Au plus près, une tuile occupe environ 1/3 de la largeur de l'écran. */
private const val MIN_TILES_ACROSS = 3.2f

/**
 * Plateau dessiné en 3D simplifiée. Après chaque coup, la caméra se recentre et zoome
 * sur les tuiles restantes. Zoom manuel à deux doigts ; bouton « Recentrer » pour revenir.
 */
@Composable
fun BoardCanvas(
    game: Game,
    version: Int,
    hintTiles: List<Int>,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val geometry = remember(game) { TileGeometry(game.board.positions) }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labels = remember(textMeasurer, density) {
        val style = TextStyle(
            fontSize = with(density) { 40f.toSp() },
            lineHeight = with(density) { 46f.toSp() },
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        List(TileFaces.FACE_COUNT) { face ->
            textMeasurer.measure(
                ProvisionalFaces.label(face),
                style.copy(color = ProvisionalFaces.color(face)),
            )
        }
    }

    val free = remember(game, version) { game.freeTiles() }
    val target = remember(game, version) { geometry.bounds { game.isPresent(it) } }

    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val camX = remember(game) { Animatable(0f) }
    val camY = remember(game) { Animatable(0f) }
    val camScale = remember(game) { Animatable(1f) }
    var cameraReady by remember(game) { mutableStateOf(false) }
    var userZoom by remember(game) { mutableFloatStateOf(1f) }
    var userPan by remember(game) { mutableStateOf(Offset.Zero) }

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

    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewSize = it }
                .pointerInput(game) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val old = userZoom
                        val new = (old * zoom).coerceIn(1f, MAX_USER_ZOOM)
                        val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
                        // Zoom centré sur les doigts : le point sous les doigts reste immobile.
                        userPan = fromCenter - (fromCenter - userPan) * (new / old) + pan
                        userZoom = new
                    }
                }
                .pointerInput(game) {
                    detectTapGestures { pos ->
                        val s = camScale.value * userZoom
                        val wx = (pos.x - size.width / 2f - userPan.x) / s + camX.value
                        val wy = (pos.y - size.height / 2f - userPan.y) / s + camY.value
                        geometry.hitTest(wx, wy) { game.isPresent(it) }?.let(onTap)
                    }
                },
        ) {
            if (!cameraReady) return@Canvas
            val s = camScale.value * userZoom
            withTransform({
                translate(
                    size.width / 2f + userPan.x - camX.value * s,
                    size.height / 2f + userPan.y - camY.value * s,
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

        if (userZoom != 1f || userPan != Offset.Zero) {
            FilledTonalButton(
                onClick = {
                    userZoom = 1f
                    userPan = Offset.Zero
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) { Text("Recentrer") }
        }
    }
}

private fun DrawScope.drawTile(
    face: WorldRect,
    body: WorldRect,
    label: androidx.compose.ui.text.TextLayoutResult,
    free: Boolean,
    selected: Boolean,
    hinted: Boolean,
) {
    val bodyTopLeft = Offset(body.left, body.top)
    val bodySize = Size(body.width, body.height)
    val faceTopLeft = Offset(face.left, face.top)
    val faceSize = Size(face.width, face.height)
    val radius = CornerRadius(12f)

    // Ombre portée, épaisseur, puis face.
    drawRoundRect(ShadowColor, bodyTopLeft + Offset(7f, 7f), bodySize, radius)
    drawRoundRect(TileSideColor, bodyTopLeft, bodySize, radius)
    drawRoundRect(TileFaceColor, faceTopLeft, faceSize, radius)
    drawRoundRect(TileEdgeColor, faceTopLeft, faceSize, radius, style = Stroke(2f))
    drawText(
        label,
        topLeft = Offset(face.centerX - label.size.width / 2f, face.centerY - label.size.height / 2f),
    )

    when {
        !free -> drawRoundRect(BlockedOverlay, bodyTopLeft, bodySize, radius)
        selected -> {
            drawRoundRect(SelectedColor.copy(alpha = 0.30f), faceTopLeft, faceSize, radius)
            drawRoundRect(SelectedColor, faceTopLeft, faceSize, radius, style = Stroke(6f))
        }
    }
    if (hinted) drawRoundRect(HintColor, faceTopLeft, faceSize, radius, style = Stroke(7f))
}
