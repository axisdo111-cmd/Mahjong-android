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
import fr.daniel.mahjong.ui.home.HomeScreen
import fr.daniel.mahjong.ui.layouts.LayoutsScreen
import fr.daniel.mahjong.ui.settings.SettingsScreen
import fr.daniel.mahjong.ui.setup.NewGameScreen
import fr.daniel.mahjong.ui.stats.StatsScreen
import fr.daniel.mahjong.ui.theme.MahjongTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MahjongTheme {
                val vm = gameViewModel
                // Retour : écran précédent ; depuis l'accueil, Android ferme l'appli.
                BackHandler(enabled = vm.screen != Screen.HOME) { vm.back() }
                when (vm.screen) {
                    Screen.HOME -> HomeScreen(vm)
                    Screen.NEW_GAME -> NewGameScreen(vm)
                    Screen.LAYOUTS -> LayoutsScreen(vm)
                    Screen.GAME -> GameScreen(vm)
                    Screen.STATS -> StatsScreen(vm)
                    Screen.SETTINGS -> SettingsScreen(vm)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onForeground()
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.onBackground()
    }
}
