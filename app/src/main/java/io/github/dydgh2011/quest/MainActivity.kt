package io.github.dydgh2011.quest

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.dydgh2011.quest.ui.QuestNavHost
import io.github.dydgh2011.quest.ui.theme.QuestTheme
import io.github.dydgh2011.quest.widget.WidgetLinks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    /** Screen a widget tap asked for, until the nav host has moved there. */
    private val pendingRoute = MutableStateFlow<String?>(null)

    /**
     * The app's own text is English only, so its window uses an English locale too. Otherwise
     * Material components such as the date picker would follow the phone's language.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(Configuration().apply { setLocale(Locale.ENGLISH) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark (DQ window style), so force light system-bar icons
        // even when the phone itself is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // On recreation (rotation etc.) the old intent was already handled.
        if (savedInstanceState == null) pendingRoute.value = WidgetLinks.routeFor(intent)
        setContent {
            val route by pendingRoute.collectAsStateWithLifecycle()
            QuestTheme {
                QuestNavHost(pendingRoute = route, onRouteHandled = { pendingRoute.value = null })
            }
        }
    }

    /**
     * launchMode="singleTop": when the app is already open, a widget tap re-uses this
     * Activity and delivers the new Intent here instead of onCreate — without this the
     * tap would just bring the app forward on whatever screen it was showing.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        WidgetLinks.routeFor(intent)?.let { pendingRoute.value = it }
    }

    override fun onResume() {
        super.onResume()
        // Coming back after 4 a.m.: close yesterday before showing anything.
        lifecycleScope.launch { appContainer.repository.sync() }
    }
}
