package fr.daniel.mahjong.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import fr.daniel.mahjong.ui.theme.GoldBright
import fr.daniel.mahjong.ui.tiles.TileTheme
import fr.daniel.mahjong.ui.theme.JadeLight
import fr.daniel.mahjong.ui.theme.Night

private val ShadowColor = Color.Black.copy(alpha = 0.35f)
private val BlockedOverlay = Night.copy(alpha = 0.55f)
private val BlockedOverlayStrong = Night.copy(alpha = 0.74f)
private val FreeOutline = Color.White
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

/** Dessine une tuile en coordonnées « monde ». */
fun DrawScope.drawTile(
    face: WorldRect,
    body: WorldRect,
    faceId: Int,
    theme: TileTheme,
    free: Boolean = true,
    selected: Boolean = false,
    hinted: Boolean = false,
    /** Opacité du contour d'indice (il pulse). */
    hintAlpha: Float = 1f,
) {
    val strong = theme.highContrast
    val bodyTopLeft = Offset(body.left, body.top)
    val bodySize = Size(body.width, body.height)
    val faceTopLeft = Offset(face.left, face.top)
    val faceSize = Size(face.width, face.height)
    val radius = CornerRadius(12f)

    // Ombre portée, épaisseur, puis face.
    drawRoundRect(ShadowColor, bodyTopLeft + Offset(7f, 7f), bodySize, radius)
    drawRoundRect(theme.palette.side, bodyTopLeft, bodySize, radius)
    drawRoundRect(theme.palette.face, faceTopLeft, faceSize, radius)
    with(theme.art) { drawFace(faceId, face) }
    drawRoundRect(theme.palette.edge, faceTopLeft, faceSize, radius, style = Stroke(2f))

    when {
        !free -> drawRoundRect(if (strong) BlockedOverlayStrong else BlockedOverlay, bodyTopLeft, bodySize, radius)
        selected -> {
            drawRoundRect(SelectedColor.copy(alpha = 0.30f), faceTopLeft, faceSize, radius)
            drawRoundRect(SelectedColor, faceTopLeft, faceSize, radius, style = Stroke(if (strong) 10f else 6f))
        }
        // Fort contraste : un liseré clair désigne chaque tuile jouable.
        strong -> drawRoundRect(FreeOutline, faceTopLeft, faceSize, radius, style = Stroke(4f))
    }
    if (hinted) {
        drawRoundRect(HintColor.copy(alpha = hintAlpha), faceTopLeft, faceSize, radius, style = Stroke(if (strong) 11f else 7f))
    }
}

/** Dessine une tuile libre qui remplit le rectangle d'écran [rect] (épaisseur comprise). */
fun DrawScope.drawTileIn(rect: Rect, faceId: Int, theme: TileTheme, scale: Float = 1f) {
    val s = rect.width / TileSize.BODY_WIDTH * scale
    withTransform({
        translate(rect.center.x - TileSize.BODY_WIDTH * s / 2, rect.center.y - TileSize.BODY_HEIGHT * s / 2)
        scale(s, s, pivot = Offset.Zero)
    }) {
        drawTile(
            WorldRect(0f, 0f, TileSize.WIDTH, TileSize.HEIGHT),
            WorldRect(0f, 0f, TileSize.BODY_WIDTH, TileSize.BODY_HEIGHT),
            faceId,
            theme,
        )
    }
}
