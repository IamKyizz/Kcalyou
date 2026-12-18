package com.kyizz.kcalyou

import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class NutritionCalculatorTest {

    @Test
    fun bmr_homme_mifflinStJeor() {
        // 10*75 + 6.25*180 - 5*25 + 5 = 1755
        assertEquals(1755.0, NutritionCalculator.bmr(75.0, 180, 25, Sexe.HOMME), 0.001)
    }

    @Test
    fun bmr_femme_mifflinStJeor() {
        // 10*60 + 6.25*165 - 5*30 - 161 = 1320.25
        assertEquals(1320.25, NutritionCalculator.bmr(60.0, 165, 30, Sexe.FEMME), 0.001)
    }

    @Test
    fun maintien_homme_modere() {
        val t = NutritionCalculator.calculate(
            75.0, 180, 25, Sexe.HOMME, NiveauActivite.MODERE, Objectif.MAINTIEN
        )
        assertEquals(1755, t.bmr)
        assertEquals(2720, t.tdee)          // 1755 * 1.55 = 2720.25
        assertEquals(2720, t.calories)
        assertEquals(116, t.proteines)      // modéré, maintien : 1,55 g/kg
        assertEquals(68, t.lipides)         // 0.9 g/kg = 67.5
        // glucides = (2720 - 116*4 - 68*9) / 4 = 411
        assertEquals(411, t.glucides)
    }

    @Test
    fun perte_applique_deficit_et_proteines_2g() {
        val t = NutritionCalculator.calculate(
            60.0, 165, 30, Sexe.FEMME, NiveauActivite.LEGER, Objectif.PERTE
        )
        // TDEE = 1320.25 * 1.375 = 1815.3 -> cible 1415
        assertEquals(1415, t.calories)
        // Légèrement actif, perte : 1,6 g/kg (plafond) = 96 g et lipides 54 g, mais ensemble ils
        // dépassent 60 % de 1415 kcal : ils sont réduits pour garder 40 % de glucides.
        assertEquals(94, t.proteines)
        assertEquals(53, t.lipides)
        assertTrue(t.glucides * 4 >= 1415 * 0.40 - 10)
    }

    @Test
    fun plancher_securite_et_glucides_minimum() {
        val t = NutritionCalculator.calculate(
            150.0, 160, 60, Sexe.FEMME, NiveauActivite.SEDENTAIRE, Objectif.PERTE
        )
        assertTrue(t.calories >= 1200)
        val kcalGlucides = t.glucides * 4.0
        assertTrue(kcalGlucides >= t.calories * 0.40 - 10)
        val total = t.proteines * 4 + t.glucides * 4 + t.lipides * 9
        assertTrue(abs(total - t.calories) <= 10)
    }

    @Test
    fun katchMcArdle_si_masse_grasse_connue() {
        // 80 kg à 20 % de masse grasse → masse maigre 64 kg → BMR = 370 + 21,6 × 64 = 1752,4
        assertEquals(1752.4, NutritionCalculator.bmrKatchMcArdle(80.0, 20.0), 0.001)
        val t = NutritionCalculator.calculate(
            80.0, 180, 30, Sexe.HOMME, NiveauActivite.MODERE, Objectif.MAINTIEN, masseGrassePct = 20.0
        )
        assertTrue(t.usesBodyComposition)
        assertEquals(1752, t.bmr)
        assertEquals(124, t.proteines) // 64 kg × 1,55 × 1,25 = 124 (plafond 80 × 1,75 = 140)
    }

    @Test
    fun plafonds_proteines_selon_activite() {
        val sed = NutritionCalculator.calculate(100.0, 175, 40, Sexe.HOMME, NiveauActivite.SEDENTAIRE, Objectif.PERTE)
        assertTrue(sed.proteines <= 150)   // 1,5 g/kg max
        val tres = NutritionCalculator.calculate(70.0, 178, 25, Sexe.HOMME, NiveauActivite.TRES_ACTIF, Objectif.PERTE)
        assertEquals(140, tres.proteines)  // 2 g/kg max
        val glucidesKcal = tres.glucides * 4.0
        assertTrue(glucidesKcal >= tres.calories * 0.40 - 10)
    }

    @Test
    fun masse_grasse_aberrante_ignoree() {
        val t = NutritionCalculator.calculate(
            75.0, 180, 25, Sexe.HOMME, NiveauActivite.MODERE, Objectif.MAINTIEN, masseGrassePct = 95.0
        )
        assertEquals(1755, t.bmr) // retombe sur Mifflin-St Jeor
    }

    @Test
    fun estimation_activite_met() {
        // Course modérée : MET 9,8 × 70 kg × 0,5 h = 343 kcal
        assertEquals(343, NutritionCalculator.estimateActivityKcal(
            com.kyizz.kcalyou.data.local.SportType.COURSE,
            com.kyizz.kcalyou.data.local.Intensite.MODEREE, 30, 70.0
        ))
    }

    @Test
    fun mealType_depuis_heure() {
        assertEquals(MealType.PETIT_DEJ, MealType.fromHour(8))
        assertEquals(MealType.DEJEUNER, MealType.fromHour(12))
        assertEquals(MealType.GOUTER, MealType.fromHour(16))
        assertEquals(MealType.DINER, MealType.fromHour(20))
        assertEquals(MealType.DINER, MealType.fromHour(1))
    }
}
