package fr.daniel.mahjong.data

import fr.daniel.mahjong.engine.Difficulty
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.SavedGame
import kotlinx.serialization.Serializable
import java.io.File

/** Choix faits avant la partie ; [layoutId] null = plateau surprise. */
@Serializable
data class GameSettings(
    val mode: GameMode = GameMode.PAIRS,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val showChrono: Boolean = true,
    val timeLimit: Boolean = false,
    val layoutId: String? = null,
    val themeId: String = "classique",
)

/** Fichiers sauvegardés dans le stockage privé de l'appli. */
class Storage(dir: File) {
    val settings = JsonFile(File(dir, "reglages.json"), GameSettings.serializer())
    val game = JsonFile(File(dir, "partie.json"), SavedGame.serializer())
    val stats = JsonFile(File(dir, "statistiques.json"), Stats.serializer())
}
