package io.github.dydgh2011.quest.ui.character

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.pm.ApplicationInfo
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
import io.github.dydgh2011.quest.data.QuestRepository
import io.github.dydgh2011.quest.domain.CharacterState
import io.github.dydgh2011.quest.domain.GameConfig
import io.github.dydgh2011.quest.domain.Leveling
import io.github.dydgh2011.quest.domain.Stat
import io.github.dydgh2011.quest.ui.components.DqWindow
import io.github.dydgh2011.quest.ui.components.HeroSprite
import io.github.dydgh2011.quest.ui.components.XpBar
import io.github.dydgh2011.quest.ui.components.dayCount
import io.github.dydgh2011.quest.ui.components.meaning
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.TextWhite
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class CharacterViewModel(repository: QuestRepository) : ViewModel() {
    val character: StateFlow<CharacterState?> =
        repository.character.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer { CharacterViewModel(this[APPLICATION_KEY]!!.appContainer.repository) }
        }
    }
}

@Composable
fun CharacterScreen(
    onOpenTuning: () -> Unit = {},
    viewModel: CharacterViewModel = viewModel(factory = CharacterViewModel.Factory),
) {
    val state by viewModel.character.collectAsStateWithLifecycle()
    val c = state ?: return
    val p = c.progress
    val tier = Leveling.equipmentTierFor(p.level)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DqWindow(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                HeroSprite(tier, height = 260.dp)
                Spacer(Modifier.height(12.dp))
                Text("LV ${p.level}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Spacer(Modifier.height(8.dp))
                XpBar(p, height = 14.dp)
                Spacer(Modifier.height(4.dp))
                Text(if (p.isMaxLevel) "MAX LEVEL" else "${p.xpIntoLevel} / ${p.xpForNext} XP", color = Dim)
            }
        }

        DqWindow(Modifier.fillMaxWidth(), title = "Stats") {
            Stat.entries.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(s.label, color = Gold, modifier = Modifier.weight(0.25f))
                    Text(s.meaning, color = Dim, modifier = Modifier.weight(0.5f))
                    Text("${c.stat(s)}", color = TextWhite, fontWeight = FontWeight.Bold)
                }
            }
        }

        DqWindow(Modifier.fillMaxWidth(), title = "Equipment") {
            Text("Tier $tier / ${GameConfig.MAX_LEVEL / GameConfig.LEVELS_PER_EQUIPMENT_TIER + 1}", color = TextWhite)
            val left = Leveling.levelsToNextTier(p.level)
            Text(
                when (left) {
                    null -> "Final tier"
                    1 -> "1 level to the next tier"
                    else -> "$left levels to the next tier"
                },
                color = Dim,
            )
        }

        DqWindow(Modifier.fillMaxWidth(), title = "Record") {
            Text("Streak ${dayCount(c.currentStreak)} · Best ${dayCount(c.bestStreak)}", color = TextWhite)
            Text("${c.totalXp} XP in total", color = Dim)
        }

        // Debug builds only: entry to the widget "dev tools" (sliders + area colours).
        val context = LocalContext.current
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            OutlinedButton(onClick = onOpenTuning, modifier = Modifier.fillMaxWidth()) {
                Text("Widget tuning (dev)", color = Dim)
            }
        }
    }
}
