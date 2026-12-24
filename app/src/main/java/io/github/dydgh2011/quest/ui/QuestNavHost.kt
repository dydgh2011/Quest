package io.github.dydgh2011.quest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.dydgh2011.quest.ui.character.CharacterScreen
import io.github.dydgh2011.quest.ui.history.HistoryScreen
import io.github.dydgh2011.quest.ui.quests.QuestEditScreen
import io.github.dydgh2011.quest.ui.quests.QuestListScreen
import io.github.dydgh2011.quest.ui.theme.Dim
import io.github.dydgh2011.quest.ui.theme.Gold
import io.github.dydgh2011.quest.ui.theme.WindowBg
import io.github.dydgh2011.quest.ui.theme.WindowBgRaised
import io.github.dydgh2011.quest.ui.today.TodayScreen
import io.github.dydgh2011.quest.ui.tuning.TuningScreen
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Route names. Tab names are also the widget's "destination" values (see WidgetLinks). */
object Routes {
    /** The four tabs, swiped sideways in one pager. */
    const val MAIN = "main"
    const val TODAY = "today"
    const val QUESTS = "quests"
    const val CHARACTER = "character"
    const val HISTORY = "history"
    /** Debug-only widget tuning screen. */
    const val TUNING = "tuning"
    private const val EDIT = "edit"
    const val EDIT_PATTERN = "$EDIT?id={id}&date={date}"

    /** [id] 0 = new quest; [date] pre-selects a TODO on that day. */
    fun edit(id: Long = 0, date: LocalDate? = null) = "$EDIT?id=$id&date=${date?.toEpochDay() ?: NO_DATE}"
    const val NO_DATE = Long.MIN_VALUE
}

private data class Tab(val route: String, val icon: String, val label: String)

private val tabs = listOf(
    Tab(Routes.TODAY, "⚔", "Today"),
    Tab(Routes.QUESTS, "☰", "Quests"),
    Tab(Routes.CHARACTER, "♛", "Character"),
    Tab(Routes.HISTORY, "▦", "History"),
)

private fun tabIndex(route: String) = tabs.indexOfFirst { it.route == route }

/**
 * The tabs live side by side in a HorizontalPager, so a sideways finger swipe moves between
 * them (the bottom bar follows). Screens opened on top of the tabs — the quest editor and the
 * tuning screen — are normal navigation destinations that slide in from the right.
 */
@Composable
fun QuestNavHost(
    pendingRoute: String? = null,
    onRouteHandled: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val backStack by navController.currentBackStackEntryAsState()
    val onTabs = backStack?.destination?.route == Routes.MAIN
    val goToTab: (Int) -> Unit = { i -> scope.launch { pager.animateScrollToPage(i) } }

    Scaffold(
        containerColor = WindowBg,
        bottomBar = { if (onTabs) TabBar(pager, goToTab) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(
                navController,
                startDestination = Routes.MAIN,
                enterTransition = { slideIntoContainer(SlideDirection.Left, slideSpec) },
                exitTransition = { slideOutOfContainer(SlideDirection.Left, slideSpec) },
                popEnterTransition = { slideIntoContainer(SlideDirection.Right, slideSpec) },
                popExitTransition = { slideOutOfContainer(SlideDirection.Right, slideSpec) },
            ) {
                composable(Routes.MAIN) {
                    // Back on another tab returns to Today before leaving the app.
                    BackHandler(enabled = pager.currentPage != 0) { goToTab(0) }
                    HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                        when (tabs[page].route) {
                            Routes.TODAY -> TodayScreen(
                                onOpenCharacter = { goToTab(tabIndex(Routes.CHARACTER)) },
                                onEditQuest = { navController.navigate(Routes.edit(it)) },
                                onNewQuest = { navController.navigate(Routes.edit()) },
                                onPlanTomorrow = { tomorrow -> navController.navigate(Routes.edit(date = tomorrow)) },
                            )
                            Routes.QUESTS -> QuestListScreen(
                                onEditQuest = { navController.navigate(Routes.edit(it)) },
                                onNewQuest = { navController.navigate(Routes.edit()) },
                            )
                            Routes.CHARACTER -> CharacterScreen(onOpenTuning = { navController.navigate(Routes.TUNING) })
                            Routes.HISTORY -> HistoryScreen()
                        }
                    }
                }
                composable(Routes.TUNING) { TuningScreen() }
                composable(
                    Routes.EDIT_PATTERN,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("date") { type = NavType.LongType; defaultValue = Routes.NO_DATE },
                    ),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    val date = entry.arguments?.getLong("date")?.takeIf { it != Routes.NO_DATE }?.let(LocalDate::ofEpochDay)
                    QuestEditScreen(questId = id, defaultDate = date, onDone = { navController.popBackStack() })
                }
            }
            // A widget tap (or app launch from one) asked for a specific screen.
            LaunchedEffect(pendingRoute) {
                val route = pendingRoute ?: return@LaunchedEffect
                navController.popBackStack(Routes.MAIN, inclusive = false)
                val tab = tabIndex(route)
                if (tab >= 0) {
                    pager.scrollToPage(tab)
                } else {
                    // e.g. the quest editor: open it on top of the Today tab
                    pager.scrollToPage(0)
                    navController.navigate(route)
                }
                onRouteHandled()
            }
        }
    }
}

@Composable
private fun TabBar(pager: PagerState, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = WindowBg) {
        tabs.forEachIndexed { i, tab ->
            NavigationBarItem(
                // targetPage: the bar switches as soon as a swipe settles toward a tab
                selected = pager.targetPage == i,
                onClick = { onSelect(i) },
                icon = { Text(tab.icon, fontSize = 20.sp) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Gold,
                    selectedTextColor = Gold,
                    unselectedIconColor = Dim,
                    unselectedTextColor = Dim,
                    indicatorColor = WindowBgRaised,
                ),
            )
        }
    }
}

private val slideSpec = tween<IntOffset>(durationMillis = 260, easing = FastOutSlowInEasing)
