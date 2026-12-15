package fr.daniel.mahjong.ui.tiles

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntSize
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.game.WorldRect
import fr.daniel.mahjong.ui.theme.Ivory

/** Arrondi de la face, le même que celui du dessin de la tuile : l'image y est découpée. */
private const val FACE_RADIUS = 12f

/**
 * Thème importé : une image par face, qui couvre toute la face. Avec [badge], une pastille
 * (symbole de la famille + numéro) aide à distinguer les Cercles, Bambous et Caractères, et une
 * icône rappelle que les fleurs (et les saisons) s'associent entre elles.
 */
class ImageArt(
    private val bitmaps: List<ImageBitmap>,
    private val badge: Boolean,
    private val badgeNumbers: Map<Suit, List<TextLayoutResult>>,
) : TileArt {

    override fun DrawScope.drawFace(face: Int, area: WorldRect) {
        val image = bitmaps[face]
        // L'image couvre toute la face (sans liseré uni autour), découpée selon son arrondi.
        val clip = Path().apply {
            addRoundRect(
                RoundRect(area.left, area.top, area.left + area.width, area.top + area.height, CornerRadius(FACE_RADIUS)),
            )
        }
        clipPath(clip) {
            // Même échelle en largeur et en hauteur (pas de déformation) : l'image remplit la face,
            // centrée, et ce qui dépasse est coupé. Les images importées à l'ancien format 86 × 116
            // (plus étroit que la face 100 × 130) perdent ainsi ~2 % en haut et en bas au lieu d'être étirées.
            val s = maxOf(area.width / image.width, area.height / image.height)
            withTransform({
                translate(
                    area.left + (area.width - image.width * s) / 2,
                    area.top + (area.height - image.height * s) / 2,
                )
                scale(s, s, pivot = Offset.Zero)
            }) {
                drawImage(
                    image,
                    dstSize = IntSize(image.width, image.height),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
        if (badge) drawBadge(face, area)
    }

    private fun DrawScope.drawBadge(face: Int, area: WorldRect) {
        val suit = TileFaces.suit(face)
        val numbers = badgeNumbers[suit]
        val color = when (suit) {
            Suit.DOTS -> TileBlue
            Suit.BAMBOO -> TileGreen
            Suit.CHARACTERS -> TileRed
            Suit.FLOWER, Suit.SEASON -> TileInk
            Suit.WIND, Suit.DRAGON -> return
        }
        val topLeft = Offset(area.left + 3f, area.top + 3f)
        val size = Size(if (numbers != null) 40f else 26f, 26f)
        drawRoundRect(Ivory.copy(alpha = 0.93f), topLeft, size, CornerRadius(7f))
        drawRoundRect(color, topLeft, size, CornerRadius(7f), style = Stroke(1.5f))

        val iconCenter = Offset(topLeft.x + 13f, topLeft.y + 13f)
        when (suit) {
            Suit.DOTS -> drawCoin(iconCenter.x, iconCenter.y, 8f, color)
            Suit.BAMBOO -> drawStick(iconCenter.x, iconCenter.y, 19f, 5f, color)
            Suit.CHARACTERS -> drawRoundRect(color, Offset(iconCenter.x - 6f, iconCenter.y - 7f), Size(12f, 14f), CornerRadius(2f))
            Suit.FLOWER -> drawFlowerSymbol(1, iconCenter.x, iconCenter.y - 2f, 14f)
            Suit.SEASON -> drawSeasonSymbol(2, iconCenter.x, iconCenter.y, 12f)
            else -> Unit
        }
        numbers?.get(TileFaces.rank(face) - 1)?.let { text ->
            drawText(text, topLeft = Offset(topLeft.x + 26f, topLeft.y + 13f - text.size.height / 2f))
        }
    }
}
