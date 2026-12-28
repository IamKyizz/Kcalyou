package com.kyizz.kcalyou

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.ui.ApiKeyUiState
import com.kyizz.kcalyou.ui.apikey.ApiKeyScreen
import com.kyizz.kcalyou.ui.components.CalorieRing
import com.kyizz.kcalyou.ui.mascot.PierrotMascot
import com.kyizz.kcalyou.ui.mascot.PierrotMood
import com.kyizz.kcalyou.ui.theme.KcalyouTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Rend la mascotte (8 humeurs) et l'anneau des calories en images PNG pour vérification visuelle.
 * Sortie : app/build/previews/. Désactivé par défaut (propriété système kcalyou.previews=true).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w420dp-h900dp-xxhdpi")
class MascotRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** Dessine la vue racine dans une image (les animations infinies empêchent captureToImage). */
    private fun save(name: String) {
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            val dir = File("build/previews").apply { mkdirs() }
            FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun ecran_cle_api() {
        if (System.getProperty("kcalyou.previews") != "true") return
        compose.mainClock.autoAdvance = false
        compose.setContent {
            KcalyouTheme(darkTheme = true, dynamicColor = false) {
                Surface(contentColor = MaterialTheme.colorScheme.onSurface) {
                    ApiKeyScreen(
                        state = ApiKeyUiState(),
                        currentKey = "",
                        onSave = { _, _ -> },
                        onEdit = {},
                        onBack = null
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        save("cle_api")
    }

    @Test
    fun humeurs_et_anneaux() {
        if (System.getProperty("kcalyou.previews") != "true") return
        compose.mainClock.autoAdvance = false
        compose.setContent {
            KcalyouTheme(darkTheme = true, dynamicColor = false) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(Color(0xFF111114))
                        .padding(12.dp)
                ) {
                    PierrotMood.entries.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { mood ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    PierrotMascot(mood = mood, size = 90.dp)
                                    Text(mood.label, color = Color.White, maxLines = 1)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CalorieRing(consumed = 1500, baseTarget = 2000, bonus = 0, size = 110.dp)
                        CalorieRing(consumed = 2140, baseTarget = 2069, bonus = 0, size = 110.dp)
                        CalorieRing(consumed = 2140, baseTarget = 2069, bonus = 520, size = 110.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CalorieRing(consumed = 2450, baseTarget = 2069, bonus = 300, size = 110.dp)
                        CalorieRing(consumed = 2700, baseTarget = 2069, bonus = 0, size = 110.dp)
                        // Objectif atteint pile (à 15 kcal près)
                        CalorieRing(consumed = 2078, baseTarget = 2069, bonus = 0, size = 110.dp)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2_500)
        save("pierrot_et_anneaux")
    }

    @Test
    fun tenues_saisonnieres() {
        if (System.getProperty("kcalyou.previews") != "true") return
        compose.mainClock.autoAdvance = false
        compose.setContent {
            KcalyouTheme(darkTheme = true, dynamicColor = false) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(Color(0xFF111114))
                        .padding(12.dp)
                ) {
                    val moods = listOf(PierrotMood.RYTHME, PierrotMood.OBJECTIF, PierrotMood.SOMMEIL, PierrotMood.GROS_EXCES)
                    com.kyizz.kcalyou.ui.mascot.PierrotSeason.entries.chunked(4).forEachIndexed { r, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEachIndexed { i, season ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    PierrotMascot(mood = moods[(r + i) % moods.size], size = 90.dp, season = season)
                                    Text(season.label, color = Color.White, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_200)
        save("pierrot_saisons")
    }

    @Test
    fun entete_pierrot() {
        if (System.getProperty("kcalyou.previews") != "true") return
        compose.mainClock.autoAdvance = false
        val user = com.kyizz.kcalyou.data.nutrition.NutritionCalculator.buildUser(
            "Hugo", 25, 88.0, 188,
            com.kyizz.kcalyou.data.local.Sexe.HOMME,
            com.kyizz.kcalyou.data.local.NiveauActivite.MODERE,
            com.kyizz.kcalyou.data.local.Objectif.PERTE
        )
        val state = com.kyizz.kcalyou.ui.MainUiState(
            isLoading = false,
            user = user,
            greeting = "Bon appétit Hugo",
            subtitle = "Encore 1863 kcal pour atteindre ton objectif",
            pierrotMood = PierrotMood.RYTHME
        )
        compose.setContent {
            KcalyouTheme(darkTheme = true, dynamicColor = false) {
                Column(Modifier.background(Color(0xFF111114))) {
                    androidx.compose.material3.Surface(color = Color(0xFF111114), contentColor = Color.White) {
                        com.kyizz.kcalyou.ui.dashboard.DashboardTopBar(state, {}, {}, {})
                    }
                    Text(
                        "Objectifs : ${user.caloriesCibles} kcal · P ${user.proteinesCibles} g · G ${user.glucidesCibles} g · L ${user.lipidesCibles} g",
                        color = Color.White,
                        modifier = Modifier.padding(16.dp)
                    )
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PierrotMascot(mood = PierrotMood.GROS_EXCES, size = 110.dp)
                        PierrotMascot(mood = PierrotMood.RYTHME, size = 110.dp)
                    }
                    val reminder = com.kyizz.kcalyou.data.local.ReminderEntity(com.kyizz.kcalyou.data.local.MealType.DEJEUNER, true, 12, 30)
                        .withTimes(java.time.DayOfWeek.entries.take(5), java.time.LocalTime.of(12, 30))
                        .withTime(java.time.DayOfWeek.SATURDAY, java.time.LocalTime.of(13, 30))
                        .withTime(java.time.DayOfWeek.SUNDAY, null)
                    androidx.compose.material3.Surface(
                        color = Color(0xFF1C1C20),
                        contentColor = Color.White,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        com.kyizz.kcalyou.ui.components.ReminderRow(reminder = reminder, onChange = {}, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2_500)
        save("entete_pierrot")
    }
}
