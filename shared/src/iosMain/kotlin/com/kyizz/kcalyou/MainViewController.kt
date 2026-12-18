package com.kyizz.kcalyou

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyizz.kcalyou.platform.AppServices
import com.kyizz.kcalyou.platform.NotificationRouter
import com.kyizz.kcalyou.platform.createIosServices
import com.kyizz.kcalyou.ui.KcalAppContent
import com.kyizz.kcalyou.ui.MainViewModel
import platform.UIKit.UIViewController

/** Services de l'app iOS (créés une seule fois). */
private val services: AppServices by lazy { createIosServices() }

/** Point d'entrée appelé par l'app SwiftUI (iosApp/). */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController {
    NotificationRouter.install()
    return ComposeUIViewController {
        val viewModel: MainViewModel = viewModel { MainViewModel(services) }
        val launchMealType by NotificationRouter.pendingMeal.collectAsState()
        LaunchedEffect(Unit) { seedDemoDataIfRequested(services.dao) }
        KcalAppContent(
            viewModel = viewModel,
            launchMealType = launchMealType,
            onLaunchMealConsumed = { NotificationRouter.pendingMeal.value = null }
        )
    }
}
