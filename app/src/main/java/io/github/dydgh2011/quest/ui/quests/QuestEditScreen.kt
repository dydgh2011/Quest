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
import io.github.dydgh2011.quest.ui.components.korean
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

private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd (E)", Locale.KOREAN)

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
        Text(if (f.isNew) "새 퀘스트" else "퀘스트 수정", color = Gold, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = f.name,
            onValueChange = { v -> viewModel.update { it.copy(name = v) } },
            label = { Text("이름") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Label("카테고리 (오르는 스탯)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat.entries.forEach { s ->
                DqChoice("${s.label} ${s.korean}", f.stat == s, { viewModel.update { it.copy(stat = s) } })
            }
        }

        Label("난이도")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { d ->
                DqChoice(d.korean, f.difficulty == d, { viewModel.update { it.copy(difficulty = d) } })
            }
        }

        Label("종류")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DqChoice("일일 퀘스트 (반복)", !f.oneTime, { viewModel.update { it.copy(oneTime = false) } })
            DqChoice("TODO (한 번)", f.oneTime, { viewModel.update { it.copy(oneTime = true) } })
        }

        if (!f.oneTime) {
            Label("반복 요일")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { d ->
                    DqChoice(d.korean, d in f.days, {
                        viewModel.update { it.copy(days = if (d in it.days) it.days - d else it.days + d) }
                    })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DqChoice("매일", f.days.size == 7, { viewModel.update { it.copy(days = DayOfWeek.entries.toSet()) } })
                DqChoice("평일", f.days == DayOfWeek.entries.take(5).toSet(), {
                    viewModel.update { it.copy(days = DayOfWeek.entries.take(5).toSet()) }
                })
            }
        } else {
            Label("날짜 (못 끝내면 다음 날로 이월)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DqChoice("오늘", f.date == viewModel.today, { viewModel.update { it.copy(date = viewModel.today) } })
                DqChoice("내일", f.date == viewModel.today.plusDays(1), {
                    viewModel.update { it.copy(date = viewModel.today.plusDays(1)) }
                })
                DqChoice("날짜 선택", false, { pickDate = true })
            }
            Text(f.date.format(dateFormat), color = Dim)
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { viewModel.save(onDone) },
            enabled = f.canSave,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = WindowBg),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (f.isNew) "만들기" else "저장") }

        if (!f.isNew) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FailRed),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("삭제") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("퀘스트 삭제") },
            text = { Text("'${f.name}'을(를) 삭제할까요? 오늘 체크했다면 오늘 받은 XP는 되돌아갑니다. 지난 기록은 그대로 남아요.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(onDone) }) { Text("삭제", color = FailRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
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
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("취소") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = Dim)
}
