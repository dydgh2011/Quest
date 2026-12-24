package io.github.dydgh2011.quest.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import io.github.dydgh2011.quest.HeroArt
import kotlinx.coroutines.delay
import kotlin.math.max
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.dydgh2011.quest.domain.CharacterState
import io.github.dydgh2011.quest.domain.Difficulty
import io.github.dydgh2011.quest.domain.LevelProgress
import io.github.dydgh2011.quest.domain.Stat
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.TextWhite
import io.github.dydgh2011.quest.ui.theme.WindowBg
import io.github.dydgh2011.quest.ui.theme.WindowBgRaised

/** Dragon Quest style window: black fill inside a white Kenney double frame. */
@Composable
fun DqWindow(
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: String? = null,
    onClick: (() -> Unit)? = null,
    frame: PixelFrame = PixelFrame.WINDOW,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .pixelFrame(frame, TextWhite, fill = WindowBg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(frame.inset() + 6.dp),
    ) {
        if (title != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (trailing != null) Text(trailing, color = Dim, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
        }
        content()
    }
}

@Composable
fun XpBar(progress: LevelProgress, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val fraction = if (progress.xpForNext == 0) 1f else progress.xpIntoLevel.toFloat() / progress.xpForNext
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .pixelFrame(PixelFrame.BOX, TextWhite)
            .padding(ArtPixel * 2),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(Gold))
    }
}

@Composable
fun StatRow(character: CharacterState, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat.entries.forEach { stat ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stat.label, color = Dim, style = MaterialTheme.typography.labelMedium)
                Text("${character.stat(stat)}", color = TextWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Square check box drawn like a DQ menu cursor box. */
@Composable
fun DqCheckBox(checked: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (enabled) TextWhite else Dim
    Box(
        modifier
            .size(40.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp)
            .pixelFrame(PixelFrame.BOX, color),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Box(Modifier.size(ArtPixel * 5).background(Gold))
    }
}

/** Selectable pill used for stat / difficulty / weekday pickers. */
@Composable
fun DqChoice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .pixelFrame(PixelFrame.BOX, if (selected) Gold else Dim, fill = if (selected) WindowBgRaised else WindowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (selected) "▶$text" else text, color = if (selected) Gold else TextWhite)
    }
}

/** The part of life a stat stands for, shown next to its three-letter label. */
val Stat.meaning: String
    get() = when (this) {
        Stat.STR -> "Body"
        Stat.INT -> "Mind"
        Stat.DEX -> "Craft"
        Stat.VIT -> "Routine"
    }

val Difficulty.label: String
    get() = when (this) {
        Difficulty.EASY -> "Easy"
        Difficulty.NORMAL -> "Normal"
        Difficulty.HARD -> "Hard"
    }

fun dayCount(days: Int): String = if (days == 1) "1 day" else "$days days"

/**
 * The hero for an equipment tier, drawn so every art pixel becomes the same whole number
 * of device pixels with no smoothing — pixel art stays sharp instead of blurring.
 * The sprite is as large as fits in [height] at an integer scale.
 * If the tier has idle frames (see HeroArt), they loop every HeroArt.FRAME_MS.
 */
@Composable
fun HeroSprite(tier: Int, modifier: Modifier = Modifier, height: Dp = 80.dp) {
    val context = LocalContext.current
    val frames = remember(tier) { HeroArt.framesFor(context, tier) }
    var frame by remember(tier) { mutableIntStateOf(0) }
    if (frames.size > 1) {
        LaunchedEffect(frames) {
            while (true) {
                delay(HeroArt.FRAME_MS.toLong())
                frame = (frame + 1) % frames.size
            }
        }
    }
    val image = ImageBitmap.imageResource(frames[frame % frames.size])
    val density = LocalDensity.current
    val unit = with(density) { max(1, (height.toPx() / image.height).toInt()) }
    val w = with(density) { (image.width * unit).toDp() }
    val h = with(density) { (image.height * unit).toDp() }
    Canvas(modifier.size(w, h)) {
        drawImage(
            image,
            dstSize = IntSize(image.width * unit, image.height * unit),
            filterQuality = FilterQuality.None,
        )
    }
}
