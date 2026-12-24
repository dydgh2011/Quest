package io.github.dydgh2011.quest.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.dydgh2011.quest.R

/**
 * Galmuri11 pixel font (SIL OFL 1.1, https://github.com/quiple/galmuri).
 * License text ships in assets/licenses/galmuri_OFL.txt as the OFL requires.
 * App screens only — Glance widgets can't load custom fonts.
 */
val Galmuri = FontFamily(
    Font(R.font.galmuri11, FontWeight.Normal),
    Font(R.font.galmuri11_bold, FontWeight.Bold),
)

private val base = Typography()

// Pixel glyphs already have built-in spacing; Material's extra tracking makes them look loose.
private fun TextStyle.pixel() = copy(fontFamily = Galmuri, letterSpacing = 0.sp)

// Every Material text style uses Galmuri; sizes stay Material defaults.
val Typography = Typography(
    displayLarge = base.displayLarge.pixel(),
    displayMedium = base.displayMedium.pixel(),
    displaySmall = base.displaySmall.pixel(),
    headlineLarge = base.headlineLarge.pixel(),
    headlineMedium = base.headlineMedium.pixel(),
    headlineSmall = base.headlineSmall.pixel(),
    titleLarge = base.titleLarge.pixel(),
    titleMedium = base.titleMedium.pixel(),
    titleSmall = base.titleSmall.pixel(),
    bodyLarge = base.bodyLarge.pixel(),
    bodyMedium = base.bodyMedium.pixel(),
    bodySmall = base.bodySmall.pixel(),
    labelLarge = base.labelLarge.pixel(),
    labelMedium = base.labelMedium.pixel(),
    labelSmall = base.labelSmall.pixel(),
)
