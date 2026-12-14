package fr.daniel.mahjong.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/** Thème par défaut, aux couleurs du logo (toujours sombre, sans couleurs du fond d'écran). */
private val MahjongColors = darkColorScheme(
    primary = Gold,
    onPrimary = Night,
    primaryContainer = Gold,
    onPrimaryContainer = Night,
    secondary = Jade,
    onSecondary = Ivory,
    secondaryContainer = JadeDark,
    onSecondaryContainer = Ivory,
    tertiary = JadeLight,
    onTertiary = Night,
    background = Night,
    onBackground = Ivory,
    surface = NightLight,
    onSurface = Ivory,
    surfaceVariant = Slate,
    onSurfaceVariant = IvoryShade,
    surfaceContainer = NightLight,
    surfaceContainerHigh = NightLight,
    surfaceContainerHighest = NightLight,
    outline = Slate,
)

@Composable
fun MahjongTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MahjongColors,
        typography = Typography,
        content = content,
    )
}
