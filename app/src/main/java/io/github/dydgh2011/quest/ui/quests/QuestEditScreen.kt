package io.github.dydgh2011.quest.ui.quests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.dydgh2011.quest.appContainer
import io.github.dydgh2011.quest.data.QuestRepository
import io.github.dydgh2011.quest.domain.Difficulty
import io.github.dydgh2011.quest.domain.Quest
import io.github.dydgh2011.quest.domain.QuestSchedule
import io.github.dydgh2011.quest.domain.Stat
import io.github.dydgh2011.quest.ui.components.DqChoice
import io.github.dydgh2011.quest.ui.components.label
import io.github.dydgh2011.quest.ui.components.meaning
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.FailRed
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.WindowBg
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class QuestForm(
    val id: Long = 0,
    val name: String = "",
    val stat: Stat = Stat.VIT,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val oneTime: Boolean = false,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val date: LocalDate,
    /** Kept so editing a daily quest doesn't move its start date. */
    val original: Quest? = null,
) {
    val isNew: Boolean get() = id == 0L
    val canSave: Boolean get() = name.isNotBlank() && (oneTime || days.isNotEmpty())

    fun toQuest(): Quest = Quest(
        id = id,
        name = name.trim(),
        stat = stat,
        difficulty = difficulty,
        schedule = if (oneTime) {
            QuestSchedule.OneTime(date)
        } else {
            QuestSchedule.Repeating(days, (original?.schedule as? QuestSchedule.Repeating)?.startDate ?: LocalDate.MIN)
        },
    )
}

/**
 * @param questId 0 = new quest.
 * @param defaultDate for a new quest: pre-selects "TODO on this date" (used by the planning quest).
 */
class QuestEditViewModel(
    private val repository: QuestRepository,
    questId: Long,
    defaultDate: LocalDate?,
) : ViewModel() {
    val today: LocalDate = repository.gameToday()

    private val _form = MutableStateFlow<QuestForm?>(null)
    val form: StateFlow<QuestForm?> = _form.asStateFlow()

    init {
        viewModelScope.launch {
            val quest = if (questId != 0L) repository.quest(questId) else null
            _form.value = if (quest == null) {
                QuestForm(oneTime = defaultDate != null, date = defaultDate ?: today)
            } else {
                when (val s = quest.schedule) {
                    is QuestSchedule.Repeating -> QuestForm(quest.id, quest.name, quest.stat, quest.difficulty, false, s.days, today, quest)
                    is QuestSchedule.OneTime -> QuestForm(quest.id, quest.name, quest.stat, quest.difficulty, true, DayOfWeek.entries.toSet(), s.date, quest)
                }
            }
        }
    }

    fun update(change: (QuestForm) -> QuestForm) {
        _form.value = _form.value?.let(change)
    }

    fun save(onDone: () -> Unit) {
        val f = _form.value ?: return
        if (!f.canSave) return
        viewModelScope.launch {
            if (f.isNew) repository.addQuest(f.toQuest()) else repository.updateQuest(f.toQuest())
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        val f = _form.value ?: return
        viewModelScope.launch {
            repository.deleteQuest(f.id)
            onDone()
        }
    }

    companion object {
        fun factory(questId: Long, defaultDate: LocalDate?) = viewModelFactory {
            initializer { QuestEditViewModel(this[APPLICATION_KEY]!!.appContainer.repository, questId, defaultDate) }
        }
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuestEditScreen(
    questId: Long,
    defaultDate: LocalDate?,
    onDone: () -> Unit,
    viewModel: QuestEditViewModel = viewModel(
        key = "edit-$questId-$defaultDate",
        factory = QuestEditViewModel.factory(questId, defaultDate),
    ),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val f = form ?: return
    var confirmDelete by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    Column(
        // imePadding: keep the form above the keyboard (edge-to-edge doesn't resize for us).
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(if (f.isNew) "New quest" else "Edit quest", color = Gold, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = f.name,
            onValueChange = { v -> viewModel.update { it.copy(name = v) } },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Label("Category (the stat it raises)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat.entries.forEach { s ->
                DqChoice("${s.label} ${s.meaning}", f.stat == s, { viewModel.update { it.copy(stat = s) } })
            }
        }

        Label("Difficulty")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { d ->
                DqChoice(d.label, f.difficulty == d, { viewModel.update { it.copy(difficulty = d) } })
            }
        }

        Label("Type")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DqChoice("Daily (repeats)", !f.oneTime, { viewModel.update { it.copy(oneTime = false) } })
            DqChoice("TODO (once)", f.oneTime, { viewModel.update { it.copy(oneTime = true) } })
        }

        if (!f.oneTime) {
            Label("Repeat on")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { d ->
                    DqChoice(d.shortName, d in f.days, {
                        viewModel.update { it.copy(days = if (d in it.days) it.days - d else it.days + d) }
                    })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DqChoice("Every day", f.days.size == 7, { viewModel.update { it.copy(days = DayOfWeek.entries.toSet()) } })
                DqChoice("Weekdays", f.days == DayOfWeek.entries.take(5).toSet(), {
                    viewModel.update { it.copy(days = DayOfWeek.entries.take(5).toSet()) }
                })
            }
        } else {
            Label("Date (carries over until it's done)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DqChoice("Today", f.date == viewModel.today, { viewModel.update { it.copy(date = viewModel.today) } })
                DqChoice("Tomorrow", f.date == viewModel.today.plusDays(1), {
                    viewModel.update { it.copy(date = viewModel.today.plusDays(1)) }
                })
                DqChoice("Pick a date", false, { pickDate = true })
            }
            Text(f.date.format(dateFormat), color = Dim)
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { viewModel.save(onDone) },
            enabled = f.canSave,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = WindowBg),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (f.isNew) "Create" else "Save") }

        if (!f.isNew) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FailRed),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Delete") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete quest") },
            text = { Text("Delete \"${f.name}\"? If you checked it off today, you lose the XP it earned today. Past days stay as they are.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(onDone) }) { Text("Delete", color = FailRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    if (pickDate) {
        // DatePicker works in UTC milliseconds; convert at UTC so the picked day doesn't shift.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = f.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.update { it.copy(date = maxOf(picked, viewModel.today)) }
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = Dim)
}
