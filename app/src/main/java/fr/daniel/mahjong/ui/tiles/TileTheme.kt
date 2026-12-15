package fr.daniel.mahjong.ui.tiles

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.engine.TileFaces
import fr.daniel.mahjong.ui.game.WorldRect
import fr.daniel.mahjong.ui.theme.GoldBright
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Contenu de `assets/themes/<id>/theme.json` (écrit par tools/import_theme.py). */
@Serializable
data class ThemeManifest(
    val name: String,
    /** « illustration » : image encadrée dans la face ; « symbole » : image sur la face ivoire. */
    val style: String = "illustration",
    /** Pastille (numéro + famille) dans le coin des Cercles, Bambous et Caractères. */
    val badge: Boolean = true,
    val colors: ThemeColors = ThemeColors(),
    /** Utilisé seulement par le script d'import. */
    val cadrage: Map<String, Float> = emptyMap(),
)

@Serializable
data class ThemeColors(
    val face: String = "#F8F2E1",
    val side: String = "#369374",
    val edge: String = "#D9B36F",
)

/** Couleurs du corps de la tuile. */
data class TilePalette(val face: Color, val side: Color, val edge: Color)

/** Dessine la face (symbole ou image) d'une tuile dans [area], en coordonnées « monde ». */
interface TileArt {
    fun DrawScope.drawFace(face: Int, area: WorldRect)
}

/** Thème prêt à dessiner. */
class TileTheme(
    val id: String,
    val name: String,
    val palette: TilePalette,
    val art: TileArt,
    /** Fort contraste : tuiles bloquées plus sombres, contours plus épais. */
    val highContrast: Boolean = false,
    /** Couleur du contour de la tuile sélectionnée. */
    val selectionColor: Color = GoldBright,
)

/** Données d'un thème, chargées hors de l'interface (les images peuvent prendre un peu de temps). */
sealed interface ThemeData {
    val id: String
    val name: String

    data object Classic : ThemeData {
        override val id = ThemeRepository.CLASSIC_ID
        override val name = "Classique"
    }

    class Images(override val id: String, val manifest: ThemeManifest, val bitmaps: List<ImageBitmap>) : ThemeData {
        override val name: String get() = manifest.name
    }
}

data class ThemeChoice(val id: String, val name: String)

/** Nom de fichier standard de chaque face dans un dossier de thème. */
object TileAssetNames {
    private val winds = listOf("east", "south", "west", "north")
    private val dragons = listOf("red", "green", "white")

    fun of(face: Int): String {
        val rank = TileFaces.rank(face)
        return when (TileFaces.suit(face)) {
            Suit.DOTS -> "dots_$rank"
            Suit.BAMBOO -> "bamboo_$rank"
            Suit.CHARACTERS -> "characters_$rank"
            Suit.WIND -> "wind_${winds[rank - 1]}"
            Suit.DRAGON -> "dragon_${dragons[rank - 1]}"
            Suit.FLOWER -> "flower_$rank"
            Suit.SEASON -> "season_$rank"
        }
    }
}

/** Thèmes livrés avec l'appli : le thème classique (dessiné par le code) et ceux de `assets/themes/`. */
class ThemeRepository(private val assets: AssetManager) {
    private val json = Json { ignoreUnknownKeys = true }

    val choices: List<ThemeChoice> by lazy {
        val imported = assets.list(DIR).orEmpty().sorted().mapNotNull { id ->
            runCatching { ThemeChoice(id, manifest(id).name) }.getOrNull()
        }
        listOf(ThemeChoice(CLASSIC_ID, ThemeData.Classic.name)) + imported
    }

    private fun manifest(id: String): ThemeManifest =
        assets.open("$DIR/$id/theme.json").bufferedReader().use { json.decodeFromString(it.readText()) }

    /** Charge un thème (lecture de 42 images : à appeler hors du fil principal). */
    fun load(id: String): ThemeData {
        if (id == CLASSIC_ID) return ThemeData.Classic
        val options = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 }
        val bitmaps = List(TileFaces.FACE_COUNT) { face ->
            assets.open("$DIR/$id/${TileAssetNames.of(face)}.webp").use {
                requireNotNull(BitmapFactory.decodeStream(it, null, options)) { "Image illisible : ${TileAssetNames.of(face)}" }
                    .asImageBitmap()
            }
        }
        return ThemeData.Images(id, manifest(id), bitmaps)
    }

    companion object {
        const val DIR = "themes"
        const val CLASSIC_ID = "classique"
    }
}

fun parseColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
