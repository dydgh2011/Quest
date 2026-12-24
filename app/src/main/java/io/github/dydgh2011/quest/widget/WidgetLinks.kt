package io.github.dydgh2011.quest.widget

import android.content.Intent
import androidx.glance.action.ActionParameters
import io.github.dydgh2011.quest.ui.Routes
import java.time.LocalDate

/**
 * How a widget tap tells MainActivity where to go.
 * Glance's actionStartActivity puts ActionParameters into the Intent as extras with these key names.
 */
object WidgetLinks {
    val Destination = ActionParameters.Key<String>("destination")
    val QuestId = ActionParameters.Key<Long>("questId")
    val Date = ActionParameters.Key<Long>("date")

    const val CHARACTER = "character"
    const val HISTORY = "history"
    const val TODAY = "today"
    const val EDIT = "edit"

    /** Navigation route for a widget intent, or null if the app was opened normally. */
    fun routeFor(intent: Intent?): String? {
        val extras = intent?.extras ?: return null
        return when (extras.getString(Destination.name)) {
            CHARACTER -> Routes.CHARACTER
            HISTORY -> Routes.HISTORY
            TODAY -> Routes.TODAY
            EDIT -> Routes.edit(
                id = extras.getLong(QuestId.name, 0L),
                date = extras.getLong(Date.name, Long.MIN_VALUE)
                    .takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay),
            )
            else -> null
        }
    }
}
