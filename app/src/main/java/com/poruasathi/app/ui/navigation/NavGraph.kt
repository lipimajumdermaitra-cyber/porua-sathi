package com.poruasathi.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.poruasathi.app.R
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.doubt.DoubtScreen
import com.poruasathi.app.ui.flashcards.FlashcardsScreen
import com.poruasathi.app.ui.home.HomeScreen
import com.poruasathi.app.ui.library.LibraryScreen
import com.poruasathi.app.ui.onboarding.OnboardingScreen
import com.poruasathi.app.ui.planner.PlannerScreen
import com.poruasathi.app.ui.quiz.QuizScreen
import com.poruasathi.app.ui.settings.SettingsScreen
import com.poruasathi.app.ui.summary.SummaryScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LIBRARY = "library"
    const val DOUBT = "doubt?subject={subject}"
    const val FLASHCARDS = "flashcards"
    const val PLANNER = "planner"
    const val SUMMARY = "summary/{subject}"
    const val QUIZ = "quiz/{subject}"
    const val SETTINGS = "settings"

    fun doubt(subjectId: String? = null) = if (subjectId != null) "doubt?subject=$subjectId" else "doubt"
    fun summary(subjectId: String) = "summary/$subjectId"
    fun quiz(subjectId: String) = "quiz/$subjectId"
}

private data class BottomTab(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, R.string.nav_home, Icons.Default.Home),
    BottomTab(Routes.LIBRARY, R.string.nav_library, Icons.Default.MenuBook),
    BottomTab(Routes.DOUBT, R.string.nav_doubt, Icons.Default.QuestionAnswer),
    BottomTab(Routes.FLASHCARDS, R.string.nav_flashcards, Icons.Default.Style),
    BottomTab(Routes.PLANNER, R.string.nav_planner, Icons.Default.CalendarMonth)
)

@Composable
fun PoruaSathiNavHost(
    hasApiKey: Boolean,
    isOnline: Boolean,
    isBengali: Boolean
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute != Routes.ONBOARDING && currentRoute != Routes.SETTINGS

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        val selected = when (tab.route) {
                            Routes.DOUBT -> currentRoute?.startsWith("doubt") == true
                            else -> currentRoute == tab.route
                        }
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                val target = if (tab.route == Routes.DOUBT) Routes.doubt() else tab.route
                                navController.navigate(target) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (hasApiKey) Routes.HOME else Routes.ONBOARDING,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.HOME) {
                HomeScreen(
                    isOnline = isOnline,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                    onOpenDoubt = { subject -> navController.navigate(Routes.doubt(subject?.id)) },
                    onOpenSummary = { subject -> navController.navigate(Routes.summary(subject.id)) },
                    onOpenQuiz = { subject -> navController.navigate(Routes.quiz(subject.id)) }
                )
            }

            composable(Routes.LIBRARY) {
                LibraryScreen(isOnline = isOnline)
            }

            composable(
                route = Routes.DOUBT,
                arguments = listOf(navArgument("subject") { type = NavType.StringType; nullable = true; defaultValue = null })
            ) { entry ->
                val initialSubject = entry.arguments?.getString("subject")?.let { Subject.fromId(it) }
                DoubtScreen(
                    initialSubject = initialSubject,
                    isOnline = isOnline,
                    isBengali = isBengali
                )
            }

            composable(
                route = Routes.SUMMARY,
                arguments = listOf(navArgument("subject") { type = NavType.StringType })
            ) { entry ->
                val subject = Subject.fromId(entry.arguments?.getString("subject") ?: Subject.LIFE_SCIENCE.id)
                SummaryScreen(
                    initialSubject = subject,
                    isOnline = isOnline,
                    isBengali = isBengali,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.QUIZ,
                arguments = listOf(navArgument("subject") { type = NavType.StringType })
            ) { entry ->
                val subject = Subject.fromId(entry.arguments?.getString("subject") ?: Subject.LIFE_SCIENCE.id)
                QuizScreen(
                    initialSubject = subject,
                    isOnline = isOnline,
                    isBengali = isBengali,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.FLASHCARDS) {
                FlashcardsScreen()
            }

            composable(Routes.PLANNER) {
                PlannerScreen(isBengali = isBengali)
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onKeyDeleted = {
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }
    }
}
