package com.kyizz.kcalyou

import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import com.kyizz.kcalyou.ui.DayTotals
import com.kyizz.kcalyou.ui.MainUiState
import com.kyizz.kcalyou.ui.mascot.PierrotMood
import com.kyizz.kcalyou.ui.mascot.PierrotSpeech
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PierrotSpeechTest {

    private val day = LocalDate.of(2026, 11, 18)

    private fun meal(type: MealType, nom: String, kcal: Int, p: Int, l: Int, g: Int, ts: Long) =
        MealEntity(timestamp = ts, dateJour = day.toString(), momentRepas = type, nom = nom, calories = kcal, proteines = p, lipides = l, glucides = g)

    private fun speech(mood: PierrotMood, hour: Int, vararg meals: MealEntity, objectif: Objectif = Objectif.MAINTIEN): String {
        val state = MainUiState(
            isLoading = false,
            user = NutritionCalculator.buildUser("Test", 25, 75.0, 180, Sexe.HOMME, NiveauActivite.MODERE, objectif),
            today = day,
            selectedDate = day,
            totals = DayTotals(meals.sumOf { it.calories }, meals.sumOf { it.proteines }, meals.sumOf { it.glucides }, meals.sumOf { it.lipides }),
            mealsByType = MealType.entries.associateWith { t -> meals.filter { it.momentRepas == t } },
            pierrotMood = mood
        )
        return PierrotSpeech.lines(state, LocalTime.of(hour, 0), day).joinToString("\n")
    }

    @Test
    fun parle_du_dernier_repas_et_du_repas_oublie() {
        val text = speech(
            PierrotMood.RYTHME, 17,
            meal(MealType.PETIT_DEJ, "Tartines confiture", 350, 7, 8, 62, 1),
            meal(MealType.GOUTER, "Pomme", 80, 0, 0, 20, 2)
        )
        assertTrue(text.contains("« Pomme »"))
        assertTrue(text.contains("Je ne vois pas de déjeuner"))
        assertTrue(text.contains("g de protéines"))
    }

    @Test
    fun signale_les_lipides_au_dessus_du_repere() {
        val text = speech(PierrotMood.LEGER_EXCES, 21, meal(MealType.DINER, "Raclette", 2800, 110, 180, 180, 1))
        assertTrue(text.contains("Lipides : 74 g au-dessus"))
    }

    @Test
    fun ne_pousse_pas_a_compenser() {
        PierrotMood.entries.forEach { mood ->
            val text = speech(mood, 21, meal(MealType.DINER, "Pizza", 3300, 90, 140, 400, 1), objectif = Objectif.PERTE)
            assertFalse(text.contains("culpabilis"))
            assertFalse(text.contains("plus léger au prochain repas"))
            assertFalse(text.contains("g de protéines : ")) // cible dépassée : pas de relance
        }
    }

    @Test
    fun aucune_humeur_muette() {
        PierrotMood.entries.forEach { mood -> assertTrue(speech(mood, 9).isNotBlank()) }
    }
}
