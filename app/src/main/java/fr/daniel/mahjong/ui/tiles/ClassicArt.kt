package fr.daniel.mahjong.ui.tiles

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.game.WorldRect
import fr.daniel.mahjong.ui.theme.Ivory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Couleurs traditionnelles des tuiles.
internal val TileBlue = Color(0xFF1F4E9C)
internal val TileGreen = Color(0xFF1E7A3C)
internal val TileRed = Color(0xFFB3261E)
internal val TileInk = Color(0xFF1A1A2E)
private val Orange = Color(0xFFE67E22)
private val Pink = Color(0xFFD81B60)
private val Purple = Color(0xFF8E24AA)
private val Yellow = Color(0xFFF9A825)

/** Textes du thème classique, mesurés une fois (voir rememberClassicTexts). */
class ClassicTexts(
    val numerals: List<TextLayoutResult>,
    val wan: TextLayoutResult,
    val winds: List<TextLayoutResult>,
    val windLetters: List<TextLayoutResult>,
    val dragons: List<TextLayoutResult>,
    val flowers: List<TextLayoutResult>,
    val seasons: List<TextLayoutResult>,
    val smallNumbers: List<TextLayoutResult>,
    /** Numéros 1 à 9 des pastilles, par famille : Cercles (bleu), Bambous (vert), Caractères (rouge). */
    val badgeNumbers: Map<Suit, List<TextLayoutResult>>,
)

/** Thème classique : symboles traditionnels dessinés par le code. */
class ClassicArt(private val texts: ClassicTexts) : TileArt {

    override fun DrawScope.drawFace(face: Int, area: WorldRect) {
        val rank = TileFaces.rank(face)
        when (TileFaces.suit(face)) {
            Suit.DOTS -> drawDots(rank, area)
            Suit.BAMBOO -> drawBamboo(rank, area)
            Suit.CHARACTERS -> {
                drawCentered(texts.numerals[rank - 1], area, 0.30f)
                drawCentered(texts.wan, area, 0.68f)
            }
            Suit.WIND -> {
                drawCentered(texts.winds[rank - 1], area, 0.52f)
                drawCorner(texts.windLetters[rank - 1], area)
            }
            Suit.DRAGON -> if (rank == 3) drawWhiteDragon(area) else drawCentered(texts.dragons[rank - 1], area, 0.5f)
            Suit.FLOWER -> {
                drawFlowerSymbol(rank, area.x(0.5f), area.y(0.62f), area.width * 0.30f)
                drawCentered(texts.flowers[rank - 1], area, 0.22f)
                drawCorner(texts.smallNumbers[rank - 1], area)
            }
            Suit.SEASON -> {
                drawSeasonSymbol(rank, area.x(0.5f), area.y(0.64f), area.width * 0.30f)
                drawCentered(texts.seasons[rank - 1], area, 0.24f)
                drawCorner(texts.smallNumbers[rank - 1], area)
            }
        }
    }

    // --- Cercles ---

    private fun DrawScope.drawDots(rank: Int, area: WorldRect) {
        if (rank == 1) {
            val c = Offset(area.x(0.5f), area.y(0.5f))
            val r = area.width * 0.36f
            drawCircle(TileGreen, r, c)
            drawCircle(Ivory, r * 0.86f, c)
            drawCircle(TileRed, r * 0.72f, c)
            drawCircle(Ivory, r * 0.58f, c)
            for (i in 0 until 8) {
                val a = i * PI / 4
                drawCircle(TileBlue, r * 0.09f, Offset(c.x + (r * 0.44f * cos(a)).toFloat(), c.y + (r * 0.44f * sin(a)).toFloat()))
            }
            drawCircle(TileBlue, r * 0.2f, c)
            return
        }
        val (radius, spots) = DOT_LAYOUTS.getValue(rank)
        spots.forEach { (x, y, color) -> drawCoin(area.x(x), area.y(y), area.width * radius, color) }
    }

    // --- Bambous ---

    private fun DrawScope.drawBamboo(rank: Int, area: WorldRect) {
        if (rank == 1) {
            drawBird(area)
            return
        }
        val (height, sticks) = BAMBOO_LAYOUTS.getValue(rank)
        sticks.forEach { (x, y, color) ->
            drawStick(area.x(x), area.y(y), area.height * height, area.width * 0.085f, color)
        }
    }

    /** Le 1 de bambou : un oiseau stylisé sur sa branche. */
    private fun DrawScope.drawBird(area: WorldRect) {
        val w = area.width
        // Queue en éventail.
        listOf(-0.55f to TileBlue, -0.95f to TileGreen, -1.35f to TileBlue).forEach { (angle, color) ->
            val cx = area.x(0.42f) + (w * 0.24f * cos(angle))
            val cy = area.y(0.52f) + (w * 0.24f * sin(angle))
            drawCircle(color, w * 0.12f, Offset(cx, cy))
            drawCircle(Ivory, w * 0.06f, Offset(cx, cy))
            drawCircle(TileRed, w * 0.03f, Offset(cx, cy))
        }
        // Corps, tête, bec, œil.
        drawOval(TileGreen, Offset(area.x(0.36f), area.y(0.46f)), Size(w * 0.36f, w * 0.30f))
        drawCircle(TileRed, w * 0.08f, Offset(area.x(0.70f), area.y(0.42f)))
        val beak = Path().apply {
            moveTo(area.x(0.77f), area.y(0.40f))
            lineTo(area.x(0.88f), area.y(0.43f))
            lineTo(area.x(0.77f), area.y(0.45f))
            close()
        }
        drawPath(beak, Orange)
        drawCircle(TileInk, w * 0.018f, Offset(area.x(0.71f), area.y(0.41f)))
        // Branche et pattes.
        drawLine(TileGreen, Offset(area.x(0.18f), area.y(0.78f)), Offset(area.x(0.85f), area.y(0.74f)), strokeWidth = w * 0.05f)
        drawLine(Orange, Offset(area.x(0.50f), area.y(0.67f)), Offset(area.x(0.49f), area.y(0.76f)), strokeWidth = w * 0.025f)
        drawLine(Orange, Offset(area.x(0.58f), area.y(0.67f)), Offset(area.x(0.60f), area.y(0.755f)), strokeWidth = w * 0.025f)
    }

    // --- Dragon blanc : double cadre bleu ---

    private fun DrawScope.drawWhiteDragon(area: WorldRect) {
        val outer = Offset(area.x(0.2f), area.y(0.16f))
        val outerSize = Size(area.width * 0.6f, area.height * 0.68f)
        drawRoundRect(TileBlue, outer, outerSize, CornerRadius(6f), style = Stroke(5f))
        val inset = 8f
        drawRoundRect(
            TileBlue, outer + Offset(inset, inset), Size(outerSize.width - 2 * inset, outerSize.height - 2 * inset),
            CornerRadius(3f), style = Stroke(2f),
        )
    }

    private fun DrawScope.drawCentered(text: TextLayoutResult, area: WorldRect, yFraction: Float) {
        drawText(text, topLeft = Offset(area.centerX - text.size.width / 2f, area.y(yFraction) - text.size.height / 2f))
    }

    private fun DrawScope.drawCorner(text: TextLayoutResult, area: WorldRect) {
        drawText(text, topLeft = Offset(area.left + 7f, area.top + 4f))
    }

    private companion object {
        private data class Spot(val x: Float, val y: Float, val color: Color)

        private fun spots(vararg values: Any): List<Spot> =
            values.toList().chunked(3).map { (x, y, c) -> Spot(x as Float, y as Float, c as Color) }

        /** Rayon (fraction de la largeur) et position des cercles, pour 2 à 9. */
        val DOT_LAYOUTS: Map<Int, Pair<Float, List<Spot>>> = mapOf(
            2 to (0.17f to spots(0.5f, 0.28f, TileGreen, 0.5f, 0.72f, TileBlue)),
            3 to (0.14f to spots(0.26f, 0.22f, TileBlue, 0.5f, 0.5f, TileRed, 0.74f, 0.78f, TileGreen)),
            4 to (0.15f to spots(0.3f, 0.29f, TileBlue, 0.7f, 0.29f, TileGreen, 0.3f, 0.71f, TileGreen, 0.7f, 0.71f, TileBlue)),
            5 to (0.13f to spots(
                0.27f, 0.25f, TileBlue, 0.73f, 0.25f, TileGreen, 0.5f, 0.5f, TileRed,
                0.27f, 0.75f, TileGreen, 0.73f, 0.75f, TileBlue,
            )),
            6 to (0.13f to spots(
                0.3f, 0.2f, TileGreen, 0.7f, 0.2f, TileGreen, 0.3f, 0.5f, TileRed,
                0.7f, 0.5f, TileRed, 0.3f, 0.8f, TileRed, 0.7f, 0.8f, TileRed,
            )),
            7 to (0.11f to spots(
                0.25f, 0.14f, TileGreen, 0.5f, 0.26f, TileGreen, 0.75f, 0.38f, TileGreen,
                0.3f, 0.62f, TileRed, 0.7f, 0.62f, TileRed, 0.3f, 0.85f, TileRed, 0.7f, 0.85f, TileRed,
            )),
            8 to (0.11f to spots(
                0.3f, 0.14f, TileBlue, 0.7f, 0.14f, TileBlue, 0.3f, 0.38f, TileBlue, 0.7f, 0.38f, TileBlue,
                0.3f, 0.62f, TileBlue, 0.7f, 0.62f, TileBlue, 0.3f, 0.86f, TileBlue, 0.7f, 0.86f, TileBlue,
            )),
            9 to (0.11f to spots(
                0.22f, 0.2f, TileBlue, 0.5f, 0.2f, TileBlue, 0.78f, 0.2f, TileBlue,
                0.22f, 0.5f, TileRed, 0.5f, 0.5f, TileRed, 0.78f, 0.5f, TileRed,
                0.22f, 0.8f, TileGreen, 0.5f, 0.8f, TileGreen, 0.78f, 0.8f, TileGreen,
            )),
        )

        /** Hauteur des tiges (fraction de la hauteur) et position, pour 2 à 9. */
        val BAMBOO_LAYOUTS: Map<Int, Pair<Float, List<Spot>>> = mapOf(
            2 to (0.36f to spots(0.5f, 0.28f, TileBlue, 0.5f, 0.72f, TileGreen)),
            3 to (0.36f to spots(0.5f, 0.27f, TileBlue, 0.32f, 0.73f, TileGreen, 0.68f, 0.73f, TileGreen)),
            4 to (0.36f to spots(0.32f, 0.28f, TileBlue, 0.68f, 0.28f, TileGreen, 0.32f, 0.72f, TileGreen, 0.68f, 0.72f, TileBlue)),
            5 to (0.36f to spots(
                0.24f, 0.28f, TileGreen, 0.76f, 0.28f, TileBlue, 0.5f, 0.5f, TileRed,
                0.24f, 0.72f, TileBlue, 0.76f, 0.72f, TileGreen,
            )),
            6 to (0.36f to spots(
                0.25f, 0.28f, TileGreen, 0.5f, 0.28f, TileGreen, 0.75f, 0.28f, TileGreen,
                0.25f, 0.72f, TileBlue, 0.5f, 0.72f, TileBlue, 0.75f, 0.72f, TileBlue,
            )),
            7 to (0.26f to spots(
                0.5f, 0.17f, TileRed,
                0.25f, 0.5f, TileGreen, 0.5f, 0.5f, TileBlue, 0.75f, 0.5f, TileGreen,
                0.25f, 0.83f, TileGreen, 0.5f, 0.83f, TileBlue, 0.75f, 0.83f, TileGreen,
            )),
            8 to (0.36f to spots(
                0.2f, 0.28f, TileGreen, 0.4f, 0.28f, TileRed, 0.6f, 0.28f, TileRed, 0.8f, 0.28f, TileGreen,
                0.2f, 0.72f, TileGreen, 0.4f, 0.72f, TileBlue, 0.6f, 0.72f, TileBlue, 0.8f, 0.72f, TileGreen,
            )),
            9 to (0.26f to spots(
                0.22f, 0.19f, TileGreen, 0.5f, 0.19f, TileRed, 0.78f, 0.19f, TileBlue,
                0.22f, 0.5f, TileGreen, 0.5f, 0.5f, TileRed, 0.78f, 0.5f, TileBlue,
                0.22f, 0.81f, TileGreen, 0.5f, 0.81f, TileRed, 0.78f, 0.81f, TileBlue,
            )),
        )
    }
}

internal fun WorldRect.x(fraction: Float) = left + width * fraction
internal fun WorldRect.y(fraction: Float) = top + height * fraction

/** Un cercle (pièce) à anneaux concentriques. */
internal fun DrawScope.drawCoin(cx: Float, cy: Float, r: Float, color: Color) {
    val c = Offset(cx, cy)
    drawCircle(color, r, c)
    drawCircle(Ivory, r * 0.72f, c)
    drawCircle(color, r * 0.5f, c)
    drawCircle(Ivory, r * 0.2f, c)
}

/** Une tige de bambou verticale, avec ses nœuds et un reflet. */
internal fun DrawScope.drawStick(cx: Float, cy: Float, h: Float, w: Float, color: Color) {
    val top = cy - h / 2
    val dark = lerp(color, Color.Black, 0.35f)
    drawRoundRect(color, Offset(cx - w / 2, top), Size(w, h), CornerRadius(w / 2))
    for (t in listOf(0f, 0.5f, 1f)) {
        drawRoundRect(dark, Offset(cx - w * 0.65f, top + t * h - w * 0.2f), Size(w * 1.3f, w * 0.4f), CornerRadius(w * 0.2f))
    }
    drawLine(
        Ivory.copy(alpha = 0.55f), Offset(cx - w * 0.15f, top + h * 0.1f), Offset(cx - w * 0.15f, top + h * 0.9f),
        strokeWidth = w * 0.16f,
    )
}

/** Fleurs : prunier, orchidée, chrysanthème, bambou. */
internal fun DrawScope.drawFlowerSymbol(rank: Int, cx: Float, cy: Float, size: Float) {
    // Tige.
    drawLine(TileGreen, Offset(cx, cy), Offset(cx, cy + size * 0.95f), strokeWidth = size * 0.08f)
    if (rank == 4) {
        // Bambou : trois feuilles.
        listOf(-35f, 0f, 35f).forEach { angle ->
            rotate(angle, Offset(cx, cy + size * 0.3f)) {
                drawOval(TileGreen, Offset(cx - size * 0.12f, cy - size * 0.55f), Size(size * 0.24f, size * 0.8f))
            }
        }
        return
    }
    val color = listOf(Pink, Purple, Yellow)[rank - 1]
    val petals = if (rank == 3) 10 else 5
    for (i in 0 until petals) {
        val a = 2 * PI * i / petals
        val px = cx + (size * 0.32f * cos(a)).toFloat()
        val py = cy + (size * 0.32f * sin(a)).toFloat()
        drawCircle(color, size * (if (rank == 3) 0.16f else 0.24f), Offset(px, py))
    }
    drawCircle(Yellow, size * 0.16f, Offset(cx, cy))
    drawCircle(Orange, size * 0.07f, Offset(cx, cy))
}

/** Saisons : pousse (printemps), soleil (été), feuille (automne), flocon (hiver). */
internal fun DrawScope.drawSeasonSymbol(rank: Int, cx: Float, cy: Float, size: Float) {
    val c = Offset(cx, cy)
    when (rank) {
        1 -> {
            drawLine(TileGreen, Offset(cx, cy + size * 0.6f), Offset(cx, cy - size * 0.1f), strokeWidth = size * 0.09f)
            rotate(-40f, c) { drawOval(TileGreen, Offset(cx - size * 0.5f, cy - size * 0.2f), Size(size * 0.5f, size * 0.24f)) }
            rotate(40f, c) { drawOval(TileGreen, Offset(cx, cy - size * 0.2f), Size(size * 0.5f, size * 0.24f)) }
        }
        2 -> {
            for (i in 0 until 8) {
                val a = 2 * PI * i / 8
                drawLine(
                    TileRed,
                    Offset(cx + (size * 0.45f * cos(a)).toFloat(), cy + (size * 0.45f * sin(a)).toFloat()),
                    Offset(cx + (size * 0.7f * cos(a)).toFloat(), cy + (size * 0.7f * sin(a)).toFloat()),
                    strokeWidth = size * 0.09f,
                )
            }
            drawCircle(TileRed, size * 0.35f, c)
        }
        3 -> {
            for (i in 0 until 5) {
                rotate(-90f + i * 45f - 90f, c) {
                    drawOval(Orange, Offset(cx - size * 0.11f, cy - size * 0.62f), Size(size * 0.22f, size * 0.62f))
                }
            }
            drawLine(lerp(Orange, Color.Black, 0.3f), c, Offset(cx, cy + size * 0.6f), strokeWidth = size * 0.07f)
        }
        else -> for (i in 0 until 3) {
            rotate(i * 60f, c) {
                drawLine(TileBlue, Offset(cx, cy - size * 0.65f), Offset(cx, cy + size * 0.65f), strokeWidth = size * 0.08f)
                drawLine(TileBlue, Offset(cx - size * 0.15f, cy - size * 0.5f), Offset(cx, cy - size * 0.35f), strokeWidth = size * 0.06f)
                drawLine(TileBlue, Offset(cx + size * 0.15f, cy - size * 0.5f), Offset(cx, cy - size * 0.35f), strokeWidth = size * 0.06f)
            }
        }
    }
}
