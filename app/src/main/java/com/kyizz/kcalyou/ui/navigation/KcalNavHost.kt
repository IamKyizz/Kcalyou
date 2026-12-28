package com.kyizz.kcalyou.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.ui.MainViewModel
import com.kyizz.kcalyou.ui.apikey.ApiKeyScreen
import com.kyizz.kcalyou.ui.dashboard.DashboardScreen
import com.kyizz.kcalyou.ui.onboarding.QuizScreen
import com.kyizz.kcalyou.ui.progress.ProgressScreen
import com.kyizz.kcalyou.ui.settings.SettingsActions
import com.kyizz.kcalyou.ui.settings.SettingsScreen
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.ui.whatsnew.WHATS_NEW_VERSION
import com.kyizz.kcalyou.ui.whatsnew.WhatsNewScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val SETTINGS = "settings"
    const val PROGRESS = "progress"
    const val WHATS_NEW = "whats_new"
    const val API_KEY = "api_key"
}

/**
 * Navigation : chargement, puis quiz (premier lancement) ou Dashboard ; Réglages et Progression
 * accessibles depuis le Dashboard. [launchMealType] (appui sur une notification de rappel) ouvre
 * directement l'ajout du repas correspondant.
 */
@Composable
fun KcalNavHost(
    viewModel: MainViewModel,
    launchMealType: MealType?,
    onLaunchMealConsumed: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KcalTheme.colors.screenBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val apiKeyState by viewModel.apiKeyState.collectAsStateWithLifecycle()

    // Étape obligatoire après le quiz, ou après une mise à jour d'une version sans clé enregistrée.
    if (apiKey.isEmpty() && !state.needsOnboarding) {
        ApiKeyScreen(
            state = apiKeyState,
            currentKey = apiKey,
            onSave = { key, force -> viewModel.saveApiKey(key, force) },
            onEdit = viewModel::resetApiKeyState,
            onBack = null
        )
        return
    }

    val navController = rememberNavController()
    val startDestination = remember { if (state.needsOnboarding) Routes.ONBOARDING else Routes.DASHBOARD }

    // Quiz terminé → Dashboard ; données effacées → retour au quiz.
    LaunchedEffect(state.needsOnboarding) {
        val current = navController.currentDestination?.route
        if (!state.needsOnboarding && current == Routes.ONBOARDING) {
            navController.navigateClearingStack(Routes.DASHBOARD)
        } else if (state.needsOnboarding && current != null && current != Routes.ONBOARDING) {
            navController.navigateClearingStack(Routes.ONBOARDING)
        }
    }

    // Première ouverture après la mise à jour V2 → écran "Nouveautés" (une seule fois).
    LaunchedEffect(state.needsOnboarding, state.settings.derniereVersionVue) {
        if (!state.needsOnboarding &&
            state.settings.derniereVersionVue < WHATS_NEW_VERSION &&
            navController.currentDestination?.route == Routes.DASHBOARD
        ) {
            navController.navigate(Routes.WHATS_NEW) { launchSingleTop = true }
        }
    }

    // Notification de rappel → ajout du repas sur le Dashboard.
    LaunchedEffect(launchMealType, state.needsOnboarding) {
        val type = launchMealType ?: return@LaunchedEffect
        if (state.needsOnboarding) return@LaunchedEffect
        if (navController.currentDestination?.route != Routes.DASHBOARD) {
            navController.popBackStack(Routes.DASHBOARD, inclusive = false)
        }
        viewModel.goToToday()
        viewModel.openAddMeal(type)
        onLaunchMealConsumed()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 8 } },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(300)) },
        popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(300)) { it / 8 } },
        modifier = Modifier
            .fillMaxSize()
            .background(KcalTheme.colors.screenBackground)
    ) {
        composable(Routes.ONBOARDING) {
            QuizScreen(onFinish = viewModel::completeOnboarding)
        }
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                viewModel = viewModel,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                onOpenProgress = { navController.navigate(Routes.PROGRESS) { launchSingleTop = true } }
            )
        }
        composable(Routes.SETTINGS) {
            val user = state.user
            if (user != null) {
                SettingsScreen(
                    user = user,
                    settings = state.settings,
                    reminders = state.reminders,
                    expenditure = state.expenditure,
                    apiKey = apiKey,
                    actions = SettingsActions(
                        onBack = { navController.popBackStack() },
                        onOpenProgress = { navController.navigate(Routes.PROGRESS) { launchSingleTop = true } },
                        onUpdateProfile = viewModel::updateProfile,
                        onSetTargets = viewModel::setTargets,
                        onUpdateSettings = viewModel::updateSettings,
                        onUpdateReminder = viewModel::updateReminder,
                        onTestReminder = viewModel::sendTestReminder,
                        onReplayTutorial = {
                            viewModel.replayTutorial()
                            navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                        },
                        onWipeAll = viewModel::wipeAllData,
                        onOpenWhatsNew = { navController.navigate(Routes.WHATS_NEW) { launchSingleTop = true } },
                        onSetGalleryCleanup = viewModel::setGalleryCleanup,
                        onOpenApiKey = { navController.navigate(Routes.API_KEY) { launchSingleTop = true } }
                    )
                )
            }
        }
        composable(Routes.WHATS_NEW) {
            WhatsNewScreen(onDone = {
                viewModel.markWhatsNewSeen()
                if (!navController.popBackStack()) navController.navigateClearingStack(Routes.DASHBOARD)
            })
        }
        composable(Routes.API_KEY) {
            val close = {
                viewModel.resetApiKeyState()
                navController.popBackStack()
                Unit
            }
            ApiKeyScreen(
                state = apiKeyState,
                currentKey = apiKey,
                onSave = { key, force -> viewModel.saveApiKey(key, force, onSaved = close) },
                onEdit = viewModel::resetApiKeyState,
                onBack = close
            )
        }
        composable(Routes.PROGRESS) {
            val user = state.user
            if (user != null) {
                ProgressScreen(
                    user = user,
                    measurements = state.measurements,
                    onBack = { navController.popBackStack() },
                    onAddMeasurement = { p, t, f, m, e -> viewModel.addMeasurement(p, t, f, m, e) },
                    onDeleteMeasurement = viewModel::deleteMeasurement
                )
            }
        }
    }
}

private fun NavHostController.navigateClearingStack(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
