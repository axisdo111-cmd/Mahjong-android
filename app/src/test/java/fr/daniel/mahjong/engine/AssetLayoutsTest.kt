package fr.daniel.mahjong.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Vérifie chaque plateau livré dans `assets/layouts/` : lisible, valide, jouable dans les deux modes. */
class AssetLayoutsTest {

    private val dir = listOf(File("src/main/assets/layouts"), File("app/src/main/assets/layouts"))
        .first { it.isDirectory }

    @Test
    fun `tous les plateaux sont valides et jouables dans les deux modes`() {
        val files = dir.listFiles { f -> f.name.endsWith(".txt") }.orEmpty().sortedBy { it.name }
        assertTrue("Aucun plateau trouvé", files.isNotEmpty())
        for (file in files) {
            val id = file.name.removeSuffix(".txt")
            val layout = LayoutParser.parse(id, file.readText())
            assertTrue("$id : ${layout.problems()}", layout.problems().isEmpty())
            val board = Board(layout)
            for (mode in GameMode.entries) {
                repeat(5) { seed ->
                    try {
                        Dealer.deal(board, mode, Random(seed))
                    } catch (e: IllegalStateException) {
                        throw AssertionError("$id : injouable en mode $mode", e)
                    }
                }
            }
        }
    }
}
