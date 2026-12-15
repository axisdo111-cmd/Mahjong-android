package fr.daniel.mahjong.ui.tiles

import fr.daniel.mahjong.engine.TileFaces
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Vérifie chaque thème livré (`main` et version `perso`) : manifeste lisible et 42 images présentes. */
class AssetThemesTest {

    private val dirs = listOf("main", "perso").mapNotNull { set ->
        listOf(File("src/$set/assets/themes"), File("app/src/$set/assets/themes")).firstOrNull { it.isDirectory }
    }

    @Test
    fun `noms de fichiers uniques pour les 42 faces`() {
        val names = (0 until TileFaces.FACE_COUNT).map { TileAssetNames.of(it) }
        assertEquals(42, names.toSet().size)
        assertEquals("dots_1", names.first())
        assertEquals("season_4", names.last())
    }

    @Test
    fun `chaque theme est complet`() {
        val themes = dirs.flatMap { it.listFiles { f -> f.isDirectory }.orEmpty().toList() }
        assertTrue("aucun thème trouvé", themes.isNotEmpty())
        val ids = themes.map { it.name }
        assertEquals("thème présent dans main et perso", ids.toSet().size, ids.size)
        val json = Json { ignoreUnknownKeys = true }
        for (theme in themes) {
            val manifest = json.decodeFromString<ThemeManifest>(File(theme, "theme.json").readText())
            assertTrue("${theme.name} : nom vide", manifest.name.isNotBlank())
            assertTrue("${theme.name} : style inconnu", manifest.style in setOf("illustration", "symbole"))
            val missing = (0 until TileFaces.FACE_COUNT).map { TileAssetNames.of(it) }
                .filterNot { File(theme, "$it.webp").isFile }
            assertTrue("${theme.name} : images manquantes $missing", missing.isEmpty())
        }
    }
}
