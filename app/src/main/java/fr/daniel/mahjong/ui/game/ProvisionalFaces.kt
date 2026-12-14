package fr.daniel.mahjong.ui.game

import androidx.compose.ui.graphics.Color
import fr.daniel.mahjong.engine.Suit
import fr.daniel.mahjong.engine.TileFaces

/**
 * Faces provisoires (texte) en attendant les vrais dessins de l'étape 4.
 * Les caractères chinois viennent de la police du système.
 */
object ProvisionalFaces {
    private val chineseNumbers = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九")
    private val winds = listOf("東", "南", "西", "北")
    private val dragons = listOf("中", "發", "白")
    private val flowers = listOf("梅", "蘭", "菊", "竹")
    private val seasons = listOf("春", "夏", "秋", "冬")

    fun label(face: Int): String {
        val rank = TileFaces.rank(face)
        return when (TileFaces.suit(face)) {
            Suit.DOTS -> "$rank\n筒"
            Suit.BAMBOO -> "$rank\n條"
            Suit.CHARACTERS -> "${chineseNumbers[rank - 1]}\n萬"
            Suit.WIND -> winds[rank - 1]
            Suit.DRAGON -> dragons[rank - 1]
            Suit.FLOWER -> "${flowers[rank - 1]}\n$rank"
            Suit.SEASON -> "${seasons[rank - 1]}\n$rank"
        }
    }

    fun color(face: Int): Color = when (TileFaces.suit(face)) {
        Suit.DOTS -> Color(0xFF1F4E9C)
        Suit.BAMBOO -> Color(0xFF1E7A3C)
        Suit.CHARACTERS -> Color(0xFFB3261E)
        Suit.WIND -> Color(0xFF222222)
        Suit.DRAGON -> listOf(Color(0xFFB3261E), Color(0xFF1E7A3C), Color(0xFF1F4E9C))[TileFaces.rank(face) - 1]
        Suit.FLOWER -> Color(0xFFAD1457)
        Suit.SEASON -> Color(0xFF6A1B9A)
    }
}
