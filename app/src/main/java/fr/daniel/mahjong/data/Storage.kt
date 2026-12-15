package fr.daniel.mahjong.data

import fr.daniel.mahjong.engine.Difficulty
import fr.daniel.mahjong.engine.GameMode
import fr.daniel.mahjong.engine.SavedGame
import kotlinx.serialization.Serializable
import java.io.File

/** Choix de partie et réglages de l'appli ; [layoutId] null = plateau surprise. */
@Serializable
data class GameSettings(
    val mode: GameMode = GameMode.PAIRS,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val showChrono: Boolean = true,
    val timeLimit: Boolean = false,
    val layoutId: String? = null,
    val themeId: String = "classique",
    val sound: Boolean = true,
    val haptics: Boolean = true,
    /** Tuiles bloquées plus sombres, contours plus marqués (accessibilité). */
    val highContrast: Boolean = false,
    /** Couleur du contour de la tuile sélectionnée. */
    val selectionColor: SelectionColor = SelectionColor.GOLD,
)

/** Couleurs proposées pour la tuile sélectionnée (pas de vert : c'est la couleur de l'indice). */
@Serializable
enum class SelectionColor(val label: String, val argb: Long) {
    GOLD("Or", 0xFFF2C94C),
    RED("Rouge", 0xFFE53935),
    ORANGE("Orange", 0xFFFB8C00),
    BLUE("Bleu", 0xFF1E88E5),
    VIOLET("Violet", 0xFF8E24AA),
}

/** Fichiers sauvegardés dans le stockage privé de l'appli. */
class Storage(dir: File) {
    val settings = JsonFile(File(dir, "reglages.json"), GameSettings.serializer())
    val game = JsonFile(File(dir, "partie.json"), SavedGame.serializer())
    val stats = JsonFile(File(dir, "statistiques.json"), Stats.serializer())
}
