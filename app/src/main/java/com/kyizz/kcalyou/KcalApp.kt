package com.kyizz.kcalyou

import android.app.Application
import com.kyizz.kcalyou.platform.AppServices
import com.kyizz.kcalyou.platform.createAndroidServices
import com.kyizz.kcalyou.reminders.AndroidMealReminders

/**
 * Conteneur de dépendances de l'application (injection manuelle, sans framework).
 * Le code de l'app (données, IA, écrans) vit dans le module partagé :shared.
 */
class KcalApp : Application() {

    val services: AppServices by lazy { createAndroidServices(this, AndroidMealReminders(this)) }
}
