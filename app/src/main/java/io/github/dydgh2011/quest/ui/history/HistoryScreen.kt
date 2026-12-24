package io.github.dydgh2011.quest.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.dydgh2011.quest.appContainer
import io.github.dydgh2011.quest.data.HistoryView
import io.github.dydgh2011.quest.data.QuestRepository
import io.github.dydgh2011.quest.domain.DayStats
import io.github.dydgh2011.quest.ui.components.DqWindow
import io.github.dydgh2011.quest.ui.components.dayCount
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.HeatLevels
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.TextWhite
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Weeks shown in the app (the widget shows 16). */
private const val APP_HISTORY_WEEKS = 53
private const val CHART_DAYS = 8 * 7 + 6

class HistoryViewModel(repository: QuestRepository) : ViewModel() {
    val history: StateFlow<HistoryView?> =
        // +7: the first column starts on a Monday, up to 6 days before the plain range.
        repository.history(APP_HISTORY_WEEKS * 7 + 7).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 8 weeks + this week, for the charts. */
    val stats: StateFlow<List<DayStats>> =
        repository.dailyStats(CHART_DAYS).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    companion object {
        val Factory = viewModelFactory {
            initializer { HistoryViewModel(this[APPLICATION_KEY]!!.appContainer.repository) }
        }
    }
}

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)) {
    val state by viewModel.history.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val h = state ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DqWindow(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Current streak", color = Dim)
                    Text(dayCount(h.currentStreak), color = Gold, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("Best streak", color = Dim)
                    Text(dayCount(h.bestStreak), color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
            }
        }
        DqWindow(Modifier.fillMaxWidth(), title = "History", trailing = "Last $APP_HISTORY_WEEKS weeks") {
            HistoryGrid(h, APP_HISTORY_WEEKS, cell = 14.dp)
            Spacer(Modifier.height(10.dp))
            Legend()
        }
        DqWindow(Modifier.fillMaxWidth(), title = "Trends") {
            CompletionRateChart(stats)
            Spacer(Modifier.height(18.dp))
            WeeklyXpChart(stats)
            Spacer(Modifier.height(18.dp))
            StatGainChart(stats)
        }
    }
}

/**
 * GitHub-style grid: one column per week (Mon at top), newest week on the right.
 * Starts scrolled to the right end so this week is visible.
 */
@Composable
fun HistoryGrid(history: HistoryView, weeks: Int, cell: Dp) {
    val gap = 3.dp
    val firstMonday = history.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L)
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    Row {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            listOf("Mon", "", "Wed", "", "Fri", "", "Sun").forEach {
                Box(Modifier.height(cell), contentAlignment = Alignment.CenterStart) {
                    // explicit line height: the default one is taller than a cell and cuts the letters off
                    Text(it, color = Dim, fontSize = 9.sp, lineHeight = 11.sp)
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (w in 0 until weeks) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (d in 0 until 7) {
                        val date = firstMonday.plusDays(w * 7L + d)
                        DayCell(date, history, cell)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, history: HistoryView, size: Dp) {
    val shape = RoundedCornerShape(2.dp)
    if (date.isAfter(history.today)) {
        Box(Modifier.size(size))
        return
    }
    val color = HeatLevels[history.days[date]?.heatLevel ?: 0]
    val base = Modifier.size(size).background(color, shape)
    Box(if (date == history.today) base.border(2.dp, Gold, shape) else base)
}

@Composable
private fun Legend() {
    // GitHub-style scale: fewer → more of the day's quests done
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Less", color = Dim, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(6.dp))
        HeatLevels.forEach { color ->
            Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(3.dp))
        }
        Spacer(Modifier.width(3.dp))
        Text("More", color = Dim, style = MaterialTheme.typography.labelSmall)
    }
}
