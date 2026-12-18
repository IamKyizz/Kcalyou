package com.kyizz.kcalyou

import com.kyizz.kcalyou.data.local.AppDao
import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.SettingsEntity
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import com.kyizz.kcalyou.ui.whatsnew.WHATS_NEW_VERSION
import com.kyizz.kcalyou.util.DateUtils
import com.kyizz.kcalyou.util.now
import com.kyizz.kcalyou.util.nowMillis
import kotlinx.datetime.LocalDate
import platform.Foundation.NSProcessInfo

/**
 * Données de démonstration, uniquement si l'app est lancée avec l'argument "--demo-data"
 * (captures d'écran automatiques du simulateur sur GitHub). Jamais utilisé sinon.
 */
internal suspend fun seedDemoDataIfRequested(dao: AppDao) {
    if ("--demo-data" !in NSProcessInfo.processInfo.arguments) return
    if (dao.getUser() != null) return
    val user = NutritionCalculator.buildUser(
        "Hugo", 25, 80.0, 180, Sexe.HOMME, NiveauActivite.MODERE, Objectif.MAINTIEN
    ).copy(tutoTermine = true)
    dao.upsertSettings(SettingsEntity(derniereVersionVue = WHATS_NEW_VERSION))
    val today = DateUtils.toStorage(LocalDate.now())
    listOf(
        MealEntity(timestamp = nowMillis(), dateJour = today, momentRepas = MealType.PETIT_DEJ, nom = "Porridge aux fruits rouges", calories = 420, proteines = 14, lipides = 9, glucides = 68),
        MealEntity(timestamp = nowMillis(), dateJour = today, momentRepas = MealType.DEJEUNER, nom = "Poulet riz brocolis", calories = 650, proteines = 48, lipides = 14, glucides = 78)
    ).forEach { dao.insertMeal(it) }
    dao.upsertUser(user)
}
