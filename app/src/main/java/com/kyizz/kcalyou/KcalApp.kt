package com.kyizz.kcalyou

import android.app.Application
import com.kyizz.kcalyou.data.ai.ApiKeyStore
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import com.kyizz.kcalyou.data.local.AppDatabase

/**
 * Conteneur de dépendances de l'application (injection manuelle, sans framework).
 */
class KcalApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    val apiKeyStore: ApiKeyStore by lazy { ApiKeyStore(this) }

    val geminiService: GeminiNutritionService by lazy { GeminiNutritionService({ apiKeyStore.key.value }) }
}
