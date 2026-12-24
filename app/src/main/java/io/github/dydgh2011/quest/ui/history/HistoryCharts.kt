package io.github.dydgh2011.quest.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.dydgh2011.quest.domain.DayStats
import io.github.dydgh2011.quest.domain.Stat
import io.github.dydgh2011.quest.ui.components.meaning
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.EmptyCell
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.HeatLevels
import io.github.dydgh2011.quest.ui.theme.TextWhite
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

// Charts are drawn by hand on a Canvas (no chart library), with square ends and flat colours
// so they match the pixel-window look.

private val shortDate = DateTimeFormatter.ofPattern("M/d")

/** Share of each day's quests done over [days] (oldest left). Days with nothing scheduled are gaps. */
@Composable
fun CompletionRateChart(stats: List<DayStats>, days: Int = 30) {
    val shown = stats.takeLast(days)
    val avg = shown.mapNotNull { it.completionRate }.takeIf { it.isNotEmpty() }?.average()
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Completion, last $days days", color = TextWhite, modifier = Modifier.weight(1f))
            Text(if (avg == null) "No records" else "Average ${(avg * 100).toInt()}%", color = Dim, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val stroke = 2.dp.toPx()
            // guide lines at 0 / 50 / 100 %
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = size.height - f * size.height
                drawLine(EmptyCell, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            if (shown.size < 2) return@Canvas
            val step = size.width / (shown.size - 1)
            var prev: Offset? = null
            shown.forEachIndexed { i, day ->
                val rate = day.completionRate
                if (rate == null) {
                    prev = null
                    return@forEachIndexed
                }
                val p = Offset(i * step, size.height - rate * size.height)
                prev?.let { drawLine(Gold, it, p, strokeWidth = stroke) }
                val dot = 3.dp.toPx()
                drawRect(HeatLevels[day.progress?.heatLevel ?: 0].takeIf { rate > 0f } ?: Dim,
                    topLeft = Offset(p.x - dot, p.y - dot), size = Size(dot * 2, dot * 2))
                prev = p
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(shown.firstOrNull()?.date?.format(shortDate) ?: "", color = Dim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text("Today", color = Dim, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** XP earned per week (Monday-start), the last [weeks] weeks; the current week is on the right. */
@Composable
fun WeeklyXpChart(stats: List<DayStats>, weeks: Int = 8) {
    val byWeek = stats.groupBy { it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .toSortedMap().entries.toList().takeLast(weeks)
    val max = (byWeek.maxOfOrNull { e -> e.value.sumOf { it.xp } } ?: 0).coerceAtLeast(1)
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text("Weekly XP", color = TextWhite, modifier = Modifier.weight(1f))
            Text("This week ${byWeek.lastOrNull()?.value?.sumOf { it.xp } ?: 0} XP", color = Dim, style = MaterialTheme.typography.labelMedium)
        }
        Row(
            Modifier.fillMaxWidth().height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            byWeek.forEachIndexed { i, (start, days) ->
                val xp = days.sumOf { it.xp }
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text("$xp", color = if (i == byWeek.lastIndex) Gold else Dim, style = MaterialTheme.typography.labelSmall)
                    Box(
                        Modifier.fillMaxWidth()
                            .fillMaxHeight(0.75f * xp / max)
                            .background(if (i == byWeek.lastIndex) Gold else HeatLevels[3]),
                    )
                    Text(start.format(shortDate), color = Dim, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** How much each stat grew over the last [days] days, as horizontal bars. */
@Composable
fun StatGainChart(stats: List<DayStats>, days: Int = 30) {
    val shown = stats.takeLast(days)
    val gains = Stat.entries.associateWith { s -> shown.sumOf { it.statGains[s] ?: 0 } }
    val max = (gains.values.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Stat growth, last $days days", color = TextWhite)
        gains.forEach { (stat, gain) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stat.label, color = Gold, modifier = Modifier.width(36.dp))
                Text(stat.meaning, color = Dim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                Canvas(Modifier.weight(1f).height(12.dp)) {
                    drawRect(EmptyCell, size = size)
                    drawRect(HeatLevels[4], size = Size(size.width * gain / max, size.height))
                    drawRect(Dim, size = size, style = Stroke(1.dp.toPx()))
                }
                Text("+$gain", color = TextWhite, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}
