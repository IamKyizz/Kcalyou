package com.kyizz.kcalyou

import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.nutrition.DayValue
import com.kyizz.kcalyou.data.nutrition.ExpenditureEstimate
import com.kyizz.kcalyou.data.nutrition.ExpenditureEstimator
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenditureTest {

    private val today = LocalDate.of(2026, 12, 28)

    /** [n] jours finissant aujourd'hui, un point tous les [step] jours. */
    private fun series(n: Int, step: Int = 1, value: (Int) -> Double) =
        (0..n step step).map { DayValue(today.minusDays((n - it).toLong()), value(it)) }

    private fun estimate(weights: List<DayValue>, intake: List<DayValue>, sport: List<DayValue> = emptyList()): ExpenditureEstimate? =
        ExpenditureEstimator.estimate(1700.0, 2600.0, weights, intake, sport, today)

    private fun user(custom: Boolean = false) = NutritionCalculator.buildUser(
        "Test", 25, 75.0, 180, Sexe.HOMME, NiveauActivite.MODERE, Objectif.MAINTIEN
    ).copy(ciblesPersonnalisees = custom)

    @Test
    fun poids_stable_la_depense_egale_les_apports() {
        val e = estimate(series(28) { 75.0 }, series(28) { 2300.0 })!!
        assertEquals(2300, e.measuredTdee)
        assertTrue(e.confidence > 0.7)
        assertTrue(e.tdee in 2300..2400)
    }

    @Test
    fun perte_de_poids_la_depense_depasse_les_apports() {
        // −0,05 kg/jour × 7700 = 385 kcal de déficit quotidien
        val e = estimate(series(28) { 75.0 - 0.05 * it }, series(28) { 2300.0 })!!
        assertEquals(2690, e.measuredTdee) // 2685 arrondi à 10
        assertEquals(-0.35, e.kgPerWeek, 0.001)
    }

    @Test
    fun peu_de_pesees_la_formule_domine() {
        val few = estimate(series(14, step = 7) { 75.0 }, series(14) { 2000.0 })!!
        val many = estimate(series(28) { 75.0 }, series(28) { 2000.0 })!!
        assertTrue(few.confidence < 0.4)
        assertTrue(few.tdee > many.tdee)
    }

    @Test
    fun donnees_insuffisantes_pas_de_mesure() {
        assertNull(estimate(series(28, step = 28) { 75.0 }, series(28) { 2300.0 })) // 2 pesées
        assertNull(estimate(series(10) { 75.0 }, series(10) { 2300.0 }))            // trop court
        assertNull(estimate(series(28) { 75.0 }, series(28, step = 3) { 2300.0 }))  // 1 jour sur 3 noté
    }

    @Test
    fun jours_a_moitie_notes_ignores() {
        // Un jour sur sept à 400 kcal : c'est un oubli, il ne doit pas tirer la moyenne vers le bas.
        val e = estimate(series(28) { 75.0 }, series(28) { if (it % 7 == 0) 400.0 else 2300.0 })!!
        assertEquals(2300, e.measuredTdee)
    }

    @Test
    fun ecart_a_la_formule_borne() {
        val e = estimate(series(42) { 75.0 }, series(42) { 1000.0 })!!
        assertEquals(1950, e.tdee) // 2600 − 25 %
    }

    @Test
    fun le_sport_habituel_n_est_pas_compte_deux_fois() {
        val included = NutritionCalculator.includedSportKcal(user())
        assertEquals(614, included) // 1755 × (1,55 − 1,2)
        assertEquals(0, NutritionCalculator.sportBonus(400, included, 100))
        assertEquals(386, NutritionCalculator.sportBonus(1000, included, 100))
        assertEquals(193, NutritionCalculator.sportBonus(1000, included, 50))
        assertEquals(0, NutritionCalculator.includedSportKcal(user(custom = true)))
    }

    @Test
    fun macros_dans_les_reperes_anses_a_l_equilibre() {
        for (niveau in NiveauActivite.entries) for (poids in listOf(55.0, 75.0, 110.0)) {
            val t = NutritionCalculator.calculate(poids, 178, 25, Sexe.HOMME, niveau, Objectif.MAINTIEN)
            val label = "$niveau $poids kg : $t"
            assertEquals(label, 0.35, t.lipides * 9.0 / t.calories, 0.01)
            assertTrue(label, t.glucides * 4.0 / t.calories in 0.40..0.55)
            assertTrue(label, t.proteines * 4.0 / t.calories in 0.10..0.21)
        }
    }

    @Test
    fun la_depense_mesuree_change_l_objectif() {
        val e = estimate(series(28) { 75.0 }, series(28) { 2300.0 })!!
        assertEquals(e.tdee, NutritionCalculator.recompute(user(), e).caloriesCibles)
        assertEquals(2720, NutritionCalculator.recompute(user(custom = true), e).caloriesCibles)
    }
}
