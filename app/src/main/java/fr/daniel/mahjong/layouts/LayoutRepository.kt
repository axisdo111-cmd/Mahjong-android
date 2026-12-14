package fr.daniel.mahjong.layouts

import android.content.res.AssetManager
import fr.daniel.mahjong.engine.Layout
import fr.daniel.mahjong.engine.LayoutParser

/** Plateaux livrés avec l'appli, dans `assets/layouts/<id>.txt`. */
class LayoutRepository(private val assets: AssetManager) {

    val ids: List<String> by lazy {
        assets.list(DIR).orEmpty()
            .filter { it.endsWith(EXT) }
            .map { it.removeSuffix(EXT) }
            .sorted()
    }

    private val cache = HashMap<String, Layout>()

    fun load(id: String): Layout = cache.getOrPut(id) {
        val text = assets.open("$DIR/$id$EXT").bufferedReader().use { it.readText() }
        LayoutParser.parse(id, text)
    }

    companion object {
        const val DIR = "layouts"
        const val EXT = ".txt"
    }
}
