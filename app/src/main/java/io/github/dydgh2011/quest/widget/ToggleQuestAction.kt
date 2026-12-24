package io.github.dydgh2011.quest.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import io.github.dydgh2011.quest.appContainer

/**
 * Check / un-check a quest straight from the widget without opening the app.
 * Glance runs this in a background broadcast inside our process, so it works on the
 * lock screen too (no unlock needed, unlike opening an Activity).
 * The repository refreshes every widget after a change.
 */
class ToggleQuestAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val questId = parameters[WidgetLinks.QuestId] ?: return
        context.appContainer.repository.toggle(questId)
    }
}
