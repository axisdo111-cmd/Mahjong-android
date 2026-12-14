package fr.daniel.mahjong.ui.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.GoldBright
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.Jade
import fr.daniel.mahjong.ui.theme.JadeLight
import fr.daniel.mahjong.ui.theme.Night

// Tuiles aux couleurs du logo : corps jade, filet or, face ivoire.
private val TileFaceColor = Ivory
private val TileSideColor = Jade
private val TileEdgeColor = Gold
private val ShadowColor = Color.Black.copy(alpha = 0.35f)
private val BlockedOverlay = Night.copy(alpha = 0.55f)
private val SelectedColor = GoldBright
private val HintColor = JadeLight

/** Dimensions d'une tuile en coordonnées « monde » (communes au plateau, à la barre et aux animations). */
object TileSize {
    const val WIDTH = 100f
    const val HEIGHT = 130f
    const val LAYER_SHIFT = 10f
    const val THICKNESS = 9f
    const val BODY_WIDTH = WIDTH + THICKNESS
    const val BODY_HEIGHT = HEIGHT + THICKNESS
}

/** Étiquettes provisoires des 42 faces, mesurées une fois pour une tuile de taille « monde ». */
@Composable
fun rememberTileLabels(): List<TextLayoutResult> {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    return remember(textMeasurer, density) {
        val style = TextStyle(
            fontSize = with(density) { 40f.toSp() },
            lineHeight = with(density) { 46f.toSp() },
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        List(TileFaces.FACE_COUNT) { face ->
            textMeasurer.measure(ProvisionalFaces.label(face), style.copy(color = ProvisionalFaces.color(face)))
        }
    }
}

/** Dessine une tuile en coordonnées « monde ». */
fun DrawScope.drawTile(
    face: WorldRect,
    body: WorldRect,
    label: TextLayoutResult,
    free: Boolean = true,
    selected: Boolean = false,
    hinted: Boolean = false,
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

/** Dessine une tuile libre qui remplit le rectangle d'écran [rect] (épaisseur comprise). */
fun DrawScope.drawTileIn(rect: Rect, label: TextLayoutResult, scale: Float = 1f) {
    val s = rect.width / TileSize.BODY_WIDTH * scale
    withTransform({
        translate(rect.center.x - TileSize.BODY_WIDTH * s / 2, rect.center.y - TileSize.BODY_HEIGHT * s / 2)
        scale(s, s, pivot = Offset.Zero)
    }) {
        drawTile(
            WorldRect(0f, 0f, TileSize.WIDTH, TileSize.HEIGHT),
            WorldRect(0f, 0f, TileSize.BODY_WIDTH, TileSize.BODY_HEIGHT),
            label,
        )
    }
}
