package fr.daniel.mahjong.ui.tiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import fr.daniel.mahjong.R
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.GoldBright
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.Jade

private val ClassicPalette = TilePalette(face = Ivory, side = Jade, edge = Gold)

/** Mesure une fois tous les textes des tuiles (tailles en coordonnées « monde »). */
@Composable
fun rememberClassicTexts(): ClassicTexts {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(measurer, density) {
        val serif = FontFamily(Font(R.font.mahjong_serif))
        fun measure(text: String, size: Float, color: Color, family: FontFamily = serif) = measurer.measure(
            text,
            TextStyle(
                fontFamily = family,
                fontWeight = if (family == serif) FontWeight.Normal else FontWeight.Bold,
                fontSize = with(density) { size.toSp() },
                color = color,
            ),
        )
        ClassicTexts(
            numerals = "一二三四五六七八九".map { measure(it.toString(), 40f, TileInk) },
            wan = measure("萬", 50f, TileRed),
            winds = "東南西北".map { measure(it.toString(), 66f, TileInk) },
            windLetters = "ESON".map { measure(it.toString(), 17f, TileBlue, FontFamily.Default) },
            dragons = listOf(measure("中", 70f, TileRed), measure("發", 70f, TileGreen)),
            flowers = "梅蘭菊竹".map { measure(it.toString(), 30f, TileGreen) },
            seasons = "春夏秋冬".map { measure(it.toString(), 30f, TileBlue) },
            smallNumbers = (1..4).map { measure(it.toString(), 17f, TileRed, FontFamily.Default) },
            badgeNumbers = mapOf(
                Suit.DOTS to (1..9).map { measure(it.toString(), 19f, TileBlue, FontFamily.Default) },
                Suit.BAMBOO to (1..9).map { measure(it.toString(), 19f, TileGreen, FontFamily.Default) },
                Suit.CHARACTERS to (1..9).map { measure(it.toString(), 19f, TileRed, FontFamily.Default) },
            ),
        )
    }
}

/** Construit le thème à dessiner à partir de ses données chargées. */
@Composable
fun rememberTileTheme(data: ThemeData, highContrast: Boolean = false, selectionColor: Color = GoldBright): TileTheme {
    val texts = rememberClassicTexts()
    return remember(data, texts, highContrast, selectionColor) {
        when (data) {
            ThemeData.Classic -> TileTheme(data.id, data.name, ClassicPalette, ClassicArt(texts), highContrast, selectionColor)
            is ThemeData.Images -> {
                val colors = data.manifest.colors
                TileTheme(
                    data.id,
                    data.name,
                    TilePalette(
                        face = parseColor(colors.face, ClassicPalette.face),
                        side = parseColor(colors.side, ClassicPalette.side),
                        edge = parseColor(colors.edge, ClassicPalette.edge),
                    ),
                    ImageArt(data.bitmaps, data.manifest.badge, texts.badgeNumbers),
                    highContrast,
                    selectionColor,
                )
            }
        }
    }
}
