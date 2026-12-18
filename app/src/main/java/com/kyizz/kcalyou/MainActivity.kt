package com.kyizz.kcalyou

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.reminders.NotificationHelper
import com.kyizz.kcalyou.ui.KcalAppContent
import com.kyizz.kcalyou.ui.MainViewModel

class MainActivity : ComponentActivity() {

    /** Repas à ouvrir suite à l'appui sur une notification de rappel. */
    private var launchMealType by mutableStateOf<MealType?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.factory((application as KcalApp).services))
            KcalAppContent(
                viewModel = viewModel,
                launchMealType = launchMealType,
                onLaunchMealConsumed = { launchMealType = null },
                onDarkThemeChanged = { dark ->
                    // Icônes de la barre d'état lisibles quel que soit le thème choisi.
                    val style = if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
            )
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
