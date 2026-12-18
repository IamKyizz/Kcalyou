package com.kyizz.kcalyou

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ThemeMode
import com.kyizz.kcalyou.reminders.NotificationHelper
import com.kyizz.kcalyou.ui.MainViewModel
import com.kyizz.kcalyou.ui.navigation.KcalNavHost
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.ui.theme.KcalyouTheme

class MainActivity : ComponentActivity() {

    /** Repas à ouvrir suite à l'appui sur une notification de rappel. */
    private var launchMealType by mutableStateOf<MealType?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val settings = state.settings
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEME -> isSystemInDarkTheme()
                ThemeMode.CLAIR -> false
                ThemeMode.SOMBRE -> true
            }

            // Icônes de la barre d'état lisibles quel que soit le thème choisi.
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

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
                        onLaunchMealConsumed = { launchMealType = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val name = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_MEAL) ?: return
        launchMealType = MealType.entries.firstOrNull { it.name == name }
        intent.removeExtra(NotificationHelper.EXTRA_OPEN_MEAL)
    }
}
