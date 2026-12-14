package fr.daniel.mahjong

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import fr.daniel.mahjong.ui.game.GameScreen
import fr.daniel.mahjong.ui.game.GameViewModel
import fr.daniel.mahjong.ui.game.Screen
import fr.daniel.mahjong.ui.setup.SetupScreen
import fr.daniel.mahjong.ui.theme.MahjongTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MahjongTheme {
                when (gameViewModel.screen) {
                    Screen.SETUP -> SetupScreen(gameViewModel)
                    Screen.GAME -> {
                        // Retour : revenir au menu (la partie reste disponible).
                        BackHandler { gameViewModel.showSetup() }
                        GameScreen(gameViewModel)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.resume()
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.pause()
    }
}
