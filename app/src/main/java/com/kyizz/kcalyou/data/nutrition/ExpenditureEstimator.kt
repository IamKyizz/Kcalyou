package com.kyizz.kcalyou.data.nutrition

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow
import kotlin.math.roundToInt

/** Une valeur datée : poids (kg), calories mangées ou calories sportives d'un jour. */
data class DayValue(val day: LocalDate, val value: Double)

/** Dépense quotidienne réelle, déduite des repas notés et des pesées. */
data class ExpenditureEstimate(
    /** Dépense retenue (kcal/jour) : moyenne pondérée de la formule et de la mesure. */
    val tdee: Int,
    /** Dépense mesurée seule, avant pondération. */
    val measuredTdee: Int,
    /** Poids de la mesure dans [tdee] : 0 = formule seule, 1 = mesure seule. */
    val confidence: Double,
    /** Sport moyen noté par jour, donc déjà compris dans la dépense mesurée. */
    val averageSportKcal: Double,
    /** Tendance du poids (kg par semaine). */
    val kgPerWeek: Double,
    /** Jours entre la première et la dernière pesée utilisées. */
    val spanDays: Int
)

/**
 * Mesure la dépense par bilan d'énergie, au lieu de la supposer à partir d'un multiplicateur :
 *
 *     dépense = calories mangées en moyenne − 7700 × variation de poids (kg/jour)
 *
 * La variation de poids est la pente d'une régression linéaire (moindres carrés) sur les pesées,
 * bien moins sensible aux fluctuations d'eau que « dernière pesée − première pesée ».
 *
 * La mesure et la formule sont ensuite combinées en les pondérant par l'inverse de leur variance :
 * avec peu de pesées, la formule domine ; plus il y a de données, plus la mesure prend le dessus.
 */
object ExpenditureEstimator {

    const val WINDOW_DAYS = 42L

    /** Énergie d'un kilo de poids corporel (approximation usuelle). */
    private const val KCAL_PAR_KG = 7700.0

    private const val MIN_WEIGH_INS = 3
    private const val MIN_SPAN_DAYS = 14
    private const val MIN_LOGGED_SHARE = 0.7

    /** Bruit d'une pesée (eau, digestion…), en kg. */
    private const val WEIGHT_NOISE_KG = 0.7

    /** Erreur typique d'une formule de métabolisme × multiplicateur d'activité. */
    private const val FORMULA_ERROR = 0.12

    /** Erreur incompressible de la mesure (kcal/jour), même avec beaucoup de données. */
    private const val MEASURE_FLOOR_KCAL = 100.0

    /** En dessous de cette part du métabolisme de base, la journée est jugée mal notée. */
    private const val INCOMPLETE_DAY_SHARE = 0.5

    /** La dépense retenue reste à ± 25 % de la formule. */
    private const val MAX_DEVIATION = 0.25

    /** Null tant qu'il n'y a pas assez de données pour mesurer quoi que ce soit. */
    fun estimate(
        bmr: Double,
        formulaTdee: Double,
        weighIns: List<DayValue>,
        intake: List<DayValue>,
        sport: List<DayValue>,
        today: LocalDate
    ): ExpenditureEstimate? {
        val from = today.minusDays(WINDOW_DAYS)
        // Plusieurs pesées le même jour : on garde leur moyenne.
        val weights = weighIns
            .filter { it.day >= from && it.day <= today }
            .groupBy { it.day }
            .map { (day, values) -> DayValue(day, values.map { it.value }.average()) }
            .sortedBy { it.day }
        if (weights.size < MIN_WEIGH_INS) return null

        val first = weights.first().day
        val last = weights.last().day
        val span = ChronoUnit.DAYS.between(first, last).toInt()
        if (span < MIN_SPAN_DAYS) return null

        // Jours complets couverts par les pesées (le jour de la dernière pesée n'est pas fini).
        val eaten = intake.filter {
            it.day >= first && it.day < last && it.value >= bmr * INCOMPLETE_DAY_SHARE
        }
        if (eaten.size < span * MIN_LOGGED_SHARE) return null

        // Pente du poids par moindres carrés.
        val x = weights.map { ChronoUnit.DAYS.between(first, it.day).toDouble() }
        val meanX = x.average()
        val meanY = weights.map { it.value }.average()
        val sxx = x.sumOf { (it - meanX).pow(2) }
        val slope = x.indices.sumOf { (x[it] - meanX) * (weights[it].value - meanY) } / sxx

        val meanIntake = eaten.map { it.value }.average()
        val measured = meanIntake - KCAL_PAR_KG * slope

        // Variances : pente du poids + moyenne des apports + erreur incompressible.
        val slopeVariance = (KCAL_PAR_KG * WEIGHT_NOISE_KG).pow(2) / sxx
        val intakeVariance = eaten.sumOf { (it.value - meanIntake).pow(2) } /
            (eaten.size - 1) / eaten.size
        val measureVariance = slopeVariance + intakeVariance + MEASURE_FLOOR_KCAL.pow(2)
        val formulaVariance = (FORMULA_ERROR * formulaTdee).pow(2)
        val confidence = formulaVariance / (formulaVariance + measureVariance)

        val blended = (confidence * measured + (1 - confidence) * formulaTdee)
            .coerceIn(formulaTdee * (1 - MAX_DEVIATION), formulaTdee * (1 + MAX_DEVIATION))

        return ExpenditureEstimate(
            // Arrondi à 10 kcal : afficher l'unité laisserait croire à une précision qui n'existe pas.
            tdee = (blended / 10).roundToInt() * 10,
            measuredTdee = (measured / 10).roundToInt() * 10,
            confidence = confidence,
            averageSportKcal = sport.filter { it.day >= first && it.day < last }.sumOf { it.value } / span,
            kgPerWeek = slope * 7,
            spanDays = span
        )
    }
}
