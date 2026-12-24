package io.github.dydgh2011.quest.ui.theme

import androidx.compose.ui.graphics.Color

// Dragon Quest style window palette. Same in light and dark mode on purpose.
val WindowBg = Color(0xFF0C0D14)
val WindowBgRaised = Color(0xFF1A1C28)
val TextWhite = Color(0xFFFFFFFF)
val Dim = Color(0xFF9AA0B4)
val Gold = Color(0xFFF2C14E)
val FailRed = Color(0xFFE5534B)
val EmptyCell = Color(0xFF22252F)

/** History grid intensity, GitHub's default (dark theme) greens. Index = DayProgress.heatLevel. */
val HeatLevels = listOf(
    EmptyCell,
    Color(0xFF0E4429),
    Color(0xFF006D32),
    Color(0xFF26A641),
    Color(0xFF39D353),
)
