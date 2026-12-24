package io.github.dydgh2011.quest

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import io.github.dydgh2011.quest.data.DayCloseAlarm
import io.github.dydgh2011.quest.data.DayCloseWorker
import io.github.dydgh2011.quest.data.QuestDatabase
import io.github.dydgh2011.quest.data.QuestRepository
import io.github.dydgh2011.quest.data.RoomGameStore
import io.github.dydgh2011.quest.domain.QuestGame
import io.github.dydgh2011.quest.widget.QuestWidget
import io.github.dydgh2011.quest.widget.TuningStore

/** Manual dependency injection: one instance of each long-lived object for the whole process. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = QuestDatabase.create(appContext)
    private val store = RoomGameStore(database)
    private val game = QuestGame(store)

    /** Live widget size overrides from the debug "Widget tuning" screen. */
    val tuning = TuningStore(appContext)

    val repository = QuestRepository(database, store, game) {
        // Widgets don't observe data; they must be told to redraw.
        QuestWidget().updateAll(appContext)
    }
}

/** Registered in AndroidManifest (android:name) so it is created before any Activity, widget or Worker. */
class QuestApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        DayCloseAlarm.schedule(this)   // main 4 a.m. trigger
        DayCloseWorker.schedule(this)  // backup if the alarm is ever missed
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as QuestApp).container
