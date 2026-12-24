package io.github.dydgh2011.quest.ui.quests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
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
import io.github.dydgh2011.quest.domain.Quest
import io.github.dydgh2011.quest.domain.QuestSchedule
import io.github.dydgh2011.quest.ui.components.DqWindow
import io.github.dydgh2011.quest.ui.components.PixelFrame
import io.github.dydgh2011.quest.ui.components.korean
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.TextWhite
import io.github.dydgh2011.quest.ui.theme.WindowBg
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

class QuestListViewModel(repository: io.github.dydgh2011.quest.data.QuestRepository) : ViewModel() {
    val quests: StateFlow<List<Quest>> =
        repository.quests.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    companion object {
        val Factory = viewModelFactory {
            initializer { QuestListViewModel(this[APPLICATION_KEY]!!.appContainer.repository) }
        }
    }
}

@Composable
fun QuestListScreen(
    onEditQuest: (Long) -> Unit,
    onNewQuest: () -> Unit,
    viewModel: QuestListViewModel = viewModel(factory = QuestListViewModel.Factory),
) {
    val quests by viewModel.quests.collectAsStateWithLifecycle()
    val daily = quests.filter { it.schedule is QuestSchedule.Repeating }
    val todos = quests.filter { (it.schedule as? QuestSchedule.OneTime)?.doneOn == null && it.schedule is QuestSchedule.OneTime }
    val doneTodos = quests.filter { (it.schedule as? QuestSchedule.OneTime)?.doneOn != null }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
            item { Section("일일 퀘스트", daily.isEmpty()) }
            items(daily, key = { it.id }) { QuestLine(it, onEditQuest) }
            item { Spacer(Modifier.height(12.dp)); Section("TODO", todos.isEmpty()) }
            items(todos, key = { it.id }) { QuestLine(it, onEditQuest) }
            if (doneTodos.isNotEmpty()) {
                item { Spacer(Modifier.height(12.dp)); Section("완료한 TODO", false) }
                items(doneTodos, key = { it.id }) { QuestLine(it, onEditQuest, dimmed = true) }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        FloatingActionButton(
            onClick = onNewQuest,
            containerColor = Gold,
            contentColor = WindowBg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(28.dp),
        ) { Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Section(title: String, empty: Boolean) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(title, color = Gold, fontWeight = FontWeight.Bold)
        if (empty) Text("없음", color = Dim, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun QuestLine(quest: Quest, onEdit: (Long) -> Unit, dimmed: Boolean = false) {
    DqWindow(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).alpha(if (dimmed) 0.5f else 1f),
        onClick = { onEdit(quest.id) },
        frame = PixelFrame.CARD,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(quest.name, color = TextWhite)
                Text(scheduleText(quest.schedule), color = Dim, style = MaterialTheme.typography.bodySmall)
            }
            Text("${quest.stat.label} · ${quest.difficulty.korean}", color = Dim, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private val shortDate = DateTimeFormatter.ofPattern("M/d")

internal val DayOfWeek.korean: String
    get() = "월화수목금토일"[ordinal].toString()

fun scheduleText(schedule: QuestSchedule): String = when (schedule) {
    is QuestSchedule.Repeating ->
        if (schedule.days.size == 7) "매일" else schedule.days.sorted().joinToString("·") { it.korean }
    is QuestSchedule.OneTime -> {
        val from = "${schedule.date.format(shortDate)}부터"
        if (schedule.doneOn != null) "$from · ${schedule.doneOn.format(shortDate)} 완료" else from
    }
}
