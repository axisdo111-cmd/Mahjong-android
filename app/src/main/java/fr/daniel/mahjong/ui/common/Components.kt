package fr.daniel.mahjong.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import fr.daniel.mahjong.ui.theme.Gold
import fr.daniel.mahjong.ui.theme.Ivory
import fr.daniel.mahjong.ui.theme.IvoryShade
import fr.daniel.mahjong.ui.theme.Night
import fr.daniel.mahjong.ui.theme.NightGlow

/** Fond commun à tous les écrans. */
@Composable
fun Backdrop(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(NightGlow, Night)))) { content() }
}

/** Écran secondaire : barre avec « Retour » et titre, contenu défilant. */
@Composable
fun SubScreen(
    title: String,
    onBack: () -> Unit,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Backdrop {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("‹ Retour", color = Gold) }
                Text(title, style = MaterialTheme.typography.titleLarge, color = Ivory)
            }
            val body = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp)
            Column(
                if (scrollable) body.verticalScroll(rememberScrollState()).padding(bottom = 16.dp) else body,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = Ivory,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
}

@Composable
fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = IvoryShade, modifier = Modifier.fillMaxWidth())
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ivory, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** « ★★☆ » : étoiles obtenues sur trois. */
fun starsText(stars: Int): String = "★".repeat(stars) + "☆".repeat(3 - stars)
