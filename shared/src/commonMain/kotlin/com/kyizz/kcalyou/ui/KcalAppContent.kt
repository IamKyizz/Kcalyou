package com.kyizz.kcalyou.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ThemeMode
import com.kyizz.kcalyou.ui.navigation.KcalNavHost
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.ui.theme.KcalyouTheme

/**
 * Racine de l'interface, commune à Android et iOS : thème choisi dans les réglages puis
 * navigation. [onDarkThemeChanged] permet à la plateforme d'adapter la barre d'état.
 */
@Composable
fun KcalAppContent(
    viewModel: MainViewModel,
    launchMealType: MealType?,
    onLaunchMealConsumed: () -> Unit,
    onDarkThemeChanged: (Boolean) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEME -> isSystemInDarkTheme()
        ThemeMode.CLAIR -> false
        ThemeMode.SOMBRE -> true
    }

    // Icônes de la barre d'état lisibles quel que soit le thème choisi.
    LaunchedEffect(dark) { onDarkThemeChanged(dark) }

    KcalyouTheme(darkTheme = dark, dynamicColor = settings.couleursDynamiques) {
        // Surface racine : fixe la couleur de texte par défaut (onSurface) en clair comme en sombre.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = KcalTheme.colors.screenBackground,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            KcalNavHost(
                viewModel = viewModel,
                launchMealType = launchMealType,
                onLaunchMealConsumed = onLaunchMealConsumed
            )
        }
    }
}
