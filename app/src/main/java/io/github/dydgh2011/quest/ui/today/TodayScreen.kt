package io.github.dydgh2011.quest.ui.today

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.dydgh2011.quest.appContainer
import io.github.dydgh2011.quest.data.QuestRepository
import io.github.dydgh2011.quest.domain.Leveling
import io.github.dydgh2011.quest.domain.TodayItem
import io.github.dydgh2011.quest.domain.TodayView
import io.github.dydgh2011.quest.domain.ToggleOutcome
import io.github.dydgh2011.quest.ui.components.DqCheckBox
import io.github.dydgh2011.quest.ui.components.DqWindow
import io.github.dydgh2011.quest.ui.components.HeroSprite
import io.github.dydgh2011.quest.ui.components.StatRow
import io.github.dydgh2011.quest.ui.components.XpBar
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.TextWhite
import io.github.dydgh2011.quest.ui.theme.WindowBg
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TodayViewModel(private val repository: QuestRepository) : ViewModel() {
    val state: StateFlow<TodayView?> =
        repository.today.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _levelUp = MutableStateFlow<Int?>(null)
    /** Non-null while the level-up popup should show (the new level). */
    val levelUp: StateFlow<Int?> = _levelUp.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    fun toggle(questId: Long) {
        viewModelScope.launch {
            when (val outcome = repository.toggle(questId)) {
                is ToggleOutcome.Changed -> if (outcome.update.leveledUp) _levelUp.value = outcome.update.levelAfter
                ToggleOutcome.AutoQuest -> _messages.emit("Add a quest for tomorrow and this one completes itself")
                ToggleOutcome.NotToday -> _messages.emit("This quest isn't on today's list")
                is ToggleOutcome.Rejected -> _messages.emit(outcome.reason)
                ToggleOutcome.NotFound -> Unit
            }
        }
    }

    fun dismissLevelUp() {
        _levelUp.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { TodayViewModel(this[APPLICATION_KEY]!!.appContainer.repository) }
        }
    }
}

@Composable
fun TodayScreen(
    onOpenCharacter: () -> Unit,
    onEditQuest: (Long) -> Unit,
    onNewQuest: () -> Unit,
    onPlanTomorrow: (java.time.LocalDate) -> Unit,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val levelUp by viewModel.levelUp.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    Box(Modifier.fillMaxSize()) {
        val view = state
        if (view != null) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CharacterSummary(view, onOpenCharacter)
                DqWindow(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    title = "Today's quests",
                    trailing = "${view.progress.completed}/${view.progress.scheduled}",
                ) {
                    if (view.items.isEmpty()) {
                        Text("No quests scheduled for today", color = Dim)
                    }
                    LazyColumn {
                        items(view.items, key = { it.quest.id }) { item ->
                            QuestRow(
                                item = item,
                                onToggle = { viewModel.toggle(item.quest.id) },
                                onOpen = { if (item.isAuto) onPlanTomorrow(view.date.plusDays(1)) else onEditQuest(item.quest.id) },
                            )
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = onNewQuest,
            containerColor = Gold,
            contentColor = WindowBg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(28.dp),
        ) { Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    }

    levelUp?.let { LevelUpDialog(it, viewModel::dismissLevelUp) }
}

@Composable
private fun CharacterSummary(view: TodayView, onClick: () -> Unit) {
    val c = view.character
    val p = c.progress
    DqWindow(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroSprite(tier = Leveling.equipmentTierFor(p.level), height = 84.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("LV ${p.level}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Spacer(Modifier.weight(1f))
                    Text("${c.currentStreak}-day streak", color = TextWhite)
                }
                Spacer(Modifier.height(6.dp))
                XpBar(p)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (p.isMaxLevel) "MAX" else "${p.xpIntoLevel} / ${p.xpForNext} XP",
                    color = Dim,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        StatRow(c)
    }
}

@Composable
private fun QuestRow(item: TodayItem, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().alpha(if (item.done) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DqCheckBox(checked = item.done, enabled = !item.isAuto, onClick = onToggle)
        Row(
            Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                item.quest.name,
                color = TextWhite,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.isAuto) Text("Auto ", color = Gold, style = MaterialTheme.typography.labelSmall)
            Text(item.quest.stat.label, color = Dim, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Simple in-app level-up effect (widgets cannot animate). */
@Composable
private fun LevelUpDialog(level: Int, onDismiss: () -> Unit) {
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(level) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    Dialog(onDismissRequest = onDismiss) {
        DqWindow(Modifier.scale(scale.value), onClick = onDismiss) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("LEVEL UP!", color = Gold, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Spacer(Modifier.height(8.dp))
                Text("You reached LV $level!", color = TextWhite, fontSize = 18.sp)
                val tierUp = Leveling.equipmentTierFor(level) > Leveling.equipmentTierFor(level - 1)
                if (tierUp) {
                    Spacer(Modifier.height(12.dp))
                    HeroSprite(Leveling.equipmentTierFor(level), height = 140.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("New equipment!", color = Gold)
                }
            }
        }
    }
}
