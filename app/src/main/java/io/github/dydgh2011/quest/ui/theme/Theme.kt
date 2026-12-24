package io.github.dydgh2011.quest.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Always the dark DQ window look: no dynamic color, no light scheme.
private val DqColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = WindowBg,
    secondary = Gold,
    onSecondary = WindowBg,
    background = WindowBg,
    onBackground = TextWhite,
    surface = WindowBg,
    onSurface = TextWhite,
    surfaceVariant = WindowBgRaised,
    onSurfaceVariant = Dim,
    surfaceContainer = WindowBg,
    surfaceContainerHigh = WindowBgRaised,
    secondaryContainer = WindowBgRaised,
    onSecondaryContainer = Gold,
    outline = TextWhite,
    error = FailRed,
)

@Composable
fun QuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DqColorScheme,
        typography = Typography,
        content = content,
    )
}
