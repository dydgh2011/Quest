package io.github.dydgh2011.quest.ui.tuning

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import io.github.dydgh2011.quest.ui.components.DqWindow
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.TextWhite
import io.github.dydgh2011.quest.ui.theme.WindowBgRaised
import io.github.dydgh2011.quest.widget.TuningStore
import io.github.dydgh2011.quest.widget.TuningValues
import io.github.dydgh2011.quest.widget.WidgetTuning
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class TuningViewModel(private val store: TuningStore) : ViewModel() {
    val values: StateFlow<TuningValues> =
        store.values.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TuningValues())

    fun set(key: WidgetTuning, value: Float) = viewModelScope.launch { store.set(key, value) }
    fun setDebugAreas(on: Boolean) = viewModelScope.launch { store.setDebugAreas(on) }
    fun reset() = viewModelScope.launch { store.reset() }

    companion object {
        val Factory = viewModelFactory {
            initializer { TuningViewModel(this[APPLICATION_KEY]!!.appContainer.tuning) }
        }
    }
}

/**
 * Debug-only "dev tools" for the widget: every WidgetTuning value as a slider that updates the
 * home/lock-screen widget right away, a switch that colours the areas, and a button that copies
 * the current values as code to paste into WidgetTuning.kt.
 */
@Composable
fun TuningScreen(viewModel: TuningViewModel = viewModel(factory = TuningViewModel.Factory)) {
    val values by viewModel.values.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.padding(top = 8.dp))
            DqWindow(Modifier.fillMaxWidth(), title = "Widget tuning (dev)") {
                Text(
                    "Move a slider and the home and lock screen widgets redraw right away. Changes only apply to " +
                        "debug builds on this phone. To keep them, tap 'Copy as code' and paste over the list in WidgetTuning.kt.",
                    color = Dim, style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.padding(top = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Color the areas", color = TextWhite, modifier = Modifier.weight(1f))
                    Switch(
                        checked = values.debugAreas,
                        onCheckedChange = viewModel::setDebugAreas,
                        colors = SwitchDefaults.colors(checkedTrackColor = Gold),
                    )
                }
                Spacer(Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copy(context, values.toCode()) }) { Text("Copy as code", color = Gold) }
                    OutlinedButton(onClick = viewModel::reset) { Text("Reset all", color = Dim) }
                }
            }
        }
        items(WidgetTuning.entries, key = { it.name }) { key -> TuningRow(key, values, viewModel::set) }
        item { Spacer(Modifier.padding(bottom = 24.dp)) }
    }
}

@Composable
private fun TuningRow(key: WidgetTuning, values: TuningValues, onChange: (WidgetTuning, Float) -> Unit) {
    val saved = values[key]
    // local value while dragging; saved (and the widget redrawn) when the finger lifts
    var dragging by remember(key, saved) { mutableFloatStateOf(saved) }
    val changed = values.isChanged(key)
    Column(
        Modifier.fillMaxWidth().background(WindowBgRaised).border(1.dp, if (changed) Gold else Dim.copy(alpha = 0.4f)).padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            key.areaColor?.let { c ->
                Box(Modifier.size(14.dp).background(Color(c or 0xFF000000)))
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(key.label, color = TextWhite, style = MaterialTheme.typography.bodyMedium)
                Text(key.name, color = Dim, style = MaterialTheme.typography.labelSmall)
            }
            Text(
                format(dragging),
                color = if (changed) Gold else TextWhite,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = dragging,
            onValueChange = { dragging = it },
            onValueChangeFinished = { onChange(key, round(key, dragging)) },
            valueRange = key.min..key.max,
            colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold),
        )
        if (changed) Text("Default ${format(key.default)}", color = Dim, style = MaterialTheme.typography.labelSmall)
    }
}

/** Shares (0..1) to 2 decimals, everything else to 0.5 steps, so copied code stays tidy. */
private fun round(key: WidgetTuning, v: Float): Float =
    if (key.max <= 1f || key.name.endsWith("SCALE") || key == WidgetTuning.CHECK_PIXEL) Math.round(v * 100) / 100f
    else Math.round(v * 2) / 2f

private fun format(v: Float) = String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("WidgetTuning", text))
    Toast.makeText(context, "Copied. Paste it over the list in WidgetTuning.kt", Toast.LENGTH_SHORT).show()
}
