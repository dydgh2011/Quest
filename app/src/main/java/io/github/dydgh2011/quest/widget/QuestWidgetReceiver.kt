package io.github.dydgh2011.quest.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QuestWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuestWidget()

    /**
     * The host (home launcher or lock screen) resized the widget.
     * In SizeMode.Single Glance ignores this, so we record the new size and redraw ourselves.
     */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        WidgetSizes.fromOptions(newOptions)?.let { WidgetSizes.put(appWidgetId, it) }
        // super already holds the broadcast open (goAsync) while Glance works, so the process
        // stays alive; a second goAsync() here isn't allowed.
        redrawScope.launch {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            glanceAppWidget.update(context, glanceId)
        }
    }
}

private val redrawScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
