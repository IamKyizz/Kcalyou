package com.kyizz.kcalyou.data.nutrition

import com.kyizz.kcalyou.data.local.Intensite
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.local.SportType
import com.kyizz.kcalyou.data.local.UserEntity
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Besoins nutritionnels quotidiens calculés.
 */
data class NutritionTargets(
    /** Métabolisme de base (kcal). */
    val bmr: Int,
    /** Dépense énergétique totale (kcal) = BMR × multiplicateur d'activité. */
    val tdee: Int,
    val calories: Int,
    val proteines: Int,
    val glucides: Int,
    val lipides: Int,
    /** true si le BMR vient de la formule Katch-McArdle (masse grasse connue). */
    val usesBodyComposition: Boolean = false
)

/**
 * Calcul scientifique des besoins :
 *  1. BMR
 *       - Masse grasse connue → Katch-McArdle : 370 + 21,6 × masse maigre (kg), plus précis car
 *         il tient compte de la composition corporelle.
 *       - Sinon → Mifflin-St Jeor :
 *           Homme : 10 × poids(kg) + 6,25 × taille(cm) − 5 × âge + 5
 *           Femme : 10 × poids(kg) + 6,25 × taille(cm) − 5 × âge − 161
 *  2. TDEE = BMR × multiplicateur d'activité (1,2 → 1,9), puis corrigé par la dépense réellement
 *     mesurée dès qu'il y a assez de repas et de pesées (voir [ExpenditureEstimator])
 *  3. Calories cibles = TDEE + ajustement objectif (−400 / 0 / +300), avec un plancher de sécurité
 *  4. Macros : protéines selon l'activité (1,3 à 2,0 g/kg, plafond 1,5 g/kg pour un sédentaire
 *     et 2 g/kg pour un très actif), lipides 35 % de l'énergie (30 % au minimum si les protéines
 *     prennent beaucoup de place), glucides = le reste (au moins 40 %).
 */
object NutritionCalculator {

    // Bornes de saisie acceptées (valeurs physiologiquement plausibles).
    val AGE_RANGE = 14..100
    val POIDS_RANGE = 30.0..300.0
    val TAILLE_RANGE = 120..230
    val MASSE_GRASSE_RANGE = 3.0..70.0
    val EAU_RANGE = 30.0..80.0

    private const val KCAL_PAR_G_PROTEINE = 4.0
    private const val KCAL_PAR_G_GLUCIDE = 4.0
    private const val KCAL_PAR_G_LIPIDE = 9.0

    /** Part de l'énergie apportée par les lipides : 35 %, réduite jusqu'à 30 % si besoin. */
    private const val PART_LIPIDES = 0.35
    private const val PART_MIN_LIPIDES = 0.30

    /** Part minimale de l'énergie réservée aux glucides (bas de la fourchette ANSES 40-55 %). */
    private const val PART_MIN_GLUCIDES = 0.40

    /** Planchers caloriques de sécurité sans suivi médical. */
    private const val PLANCHER_HOMME = 1500
    private const val PLANCHER_FEMME = 1200

    /** IMC au-delà duquel le surpoids ne compte plus qu'en partie dans les besoins en protéines. */
    private const val IMC_REFERENCE = 25.0
    private const val PART_SURPOIDS = 0.25

    /** Multiplicateur d'une vie sans sport : tout ce qui dépasse, c'est de l'activité. */
    private val MULTIPLICATEUR_SANS_SPORT = NiveauActivite.SEDENTAIRE.multiplicateur

    fun bmr(poidsKg: Double, tailleCm: Int, age: Int, sexe: Sexe): Double {
        val base = 10.0 * poidsKg + 6.25 * tailleCm - 5.0 * age
        return when (sexe) {
            Sexe.HOMME -> base + 5.0
            Sexe.FEMME -> base - 161.0
        }
    }

    /** Katch-McArdle : BMR à partir de la masse maigre. */
    fun bmrKatchMcArdle(poidsKg: Double, masseGrassePct: Double): Double {
        val masseMaigre = poidsKg * (1.0 - masseGrassePct / 100.0)
        return 370.0 + 21.6 * masseMaigre
    }

    fun tdee(bmr: Double, activite: NiveauActivite): Double = bmr * activite.multiplicateur

    private fun bestBmr(poidsKg: Double, tailleCm: Int, age: Int, sexe: Sexe, fat: Double?): Double =
        if (fat != null) bmrKatchMcArdle(poidsKg, fat) else bmr(poidsKg, tailleCm, age, sexe)

    /** Poids servant au calcul des protéines : au-delà d'un IMC de 25, seul un quart du surplus compte. */
    private fun poidsDeReference(poidsKg: Double, tailleCm: Int): Double {
        val m = tailleCm / 100.0
        val seuil = IMC_REFERENCE * m * m
        return if (poidsKg <= seuil) poidsKg else seuil + (poidsKg - seuil) * PART_SURPOIDS
    }

    /** Plafond de protéines (g/kg de poids de corps) selon le niveau d'activité. */
    fun proteinesMaxGParKg(activite: NiveauActivite): Double = when (activite) {
        NiveauActivite.SEDENTAIRE -> 1.5
        NiveauActivite.LEGER -> 1.6
        NiveauActivite.MODERE -> 1.75
        NiveauActivite.ACTIF -> 1.9
        NiveauActivite.TRES_ACTIF -> 2.0
    }

    /**
     * Protéines (g/kg) : base selon l'activité, + un peu en perte de poids (préserver le muscle)
     * ou en prise de masse, sans jamais dépasser le plafond de l'activité.
     */
    fun proteinesGParKg(activite: NiveauActivite, objectif: Objectif): Double {
        val base = when (activite) {
            NiveauActivite.SEDENTAIRE -> 1.3
            NiveauActivite.LEGER -> 1.4
            NiveauActivite.MODERE -> 1.55
            NiveauActivite.ACTIF -> 1.7
            NiveauActivite.TRES_ACTIF -> 1.8
        }
        val bonus = when (objectif) {
            Objectif.PERTE -> 0.2
            Objectif.MAINTIEN -> 0.0
            Objectif.PRISE -> 0.1
        }
        return min(base + bonus, proteinesMaxGParKg(activite))
    }

    fun calculate(
        poidsKg: Double,
        tailleCm: Int,
        age: Int,
        sexe: Sexe,
        activite: NiveauActivite,
        objectif: Objectif,
        masseGrassePct: Double? = null,
        expenditure: ExpenditureEstimate? = null
    ): NutritionTargets {
        val fat = masseGrassePct?.takeIf { it in MASSE_GRASSE_RANGE }
        val bmr = bestBmr(poidsKg, tailleCm, age, sexe, fat)
        val formulaTdee = tdee(bmr, activite)
        val tdee = expenditure?.tdee?.toDouble() ?: formulaTdee

        // Calories cibles avec plancher, sans jamais imposer plus que la dépense réelle.
        val plancher = if (sexe == Sexe.HOMME) PLANCHER_HOMME else PLANCHER_FEMME
        val brut = tdee + objectif.ajustementKcal
        val calories = max(brut, min(plancher.toDouble(), formulaTdee)).roundToInt()

        // Protéines : selon l'activité (plafond 1,5 g/kg sédentaire → 2 g/kg très actif).
        // Masse grasse connue : calcul à la masse maigre (plus juste en cas de surpoids), même plafond.
        val gParKg = proteinesGParKg(activite, objectif)
        val plafond = poidsKg * proteinesMaxGParKg(activite)
        var proteinesG = if (fat != null) {
            min(poidsKg * (1.0 - fat / 100.0) * gParKg * 1.25, plafond)
        } else {
            poidsDeReference(poidsKg, tailleCm) * gParKg
        }

        // Les glucides gardent au moins 40 % de l'énergie : on rogne d'abord les lipides (35 → 30 %),
        // puis seulement les protéines, qui protègent le muscle en perte de poids.
        proteinesG = min(proteinesG, calories * (1.0 - PART_MIN_GLUCIDES - PART_MIN_LIPIDES) / KCAL_PAR_G_PROTEINE)
        val partProteines = proteinesG * KCAL_PAR_G_PROTEINE / calories
        val partLipides = (1.0 - PART_MIN_GLUCIDES - partProteines).coerceIn(PART_MIN_LIPIDES, PART_LIPIDES)
        val lipidesG = calories * partLipides / KCAL_PAR_G_LIPIDE

        val proteines = proteinesG.roundToInt()
        val lipides = lipidesG.roundToInt()
        val kcalGlucides = calories - proteines * KCAL_PAR_G_PROTEINE - lipides * KCAL_PAR_G_LIPIDE
        val glucides = max(0.0, kcalGlucides / KCAL_PAR_G_GLUCIDE).roundToInt()

        return NutritionTargets(
            bmr = bmr.roundToInt(),
            tdee = tdee.roundToInt(),
            calories = calories,
            proteines = proteines,
            glucides = glucides,
            lipides = lipides,
            usesBodyComposition = fat != null
        )
    }

    /**
     * Construit le profil complet à partir des réponses du quiz, besoins calculés inclus.
     * Le tutoriel reste à faire : tutoTermine = false.
     */
    fun buildUser(
        prenom: String,
        age: Int,
        poidsKg: Double,
        tailleCm: Int,
        sexe: Sexe,
        activite: NiveauActivite,
        objectif: Objectif,
        masseGrassePct: Double? = null,
        masseMusculaireKg: Double? = null,
        eauPct: Double? = null
    ): UserEntity {
        val t = calculate(poidsKg, tailleCm, age, sexe, activite, objectif, masseGrassePct)
        return UserEntity(
            prenom = prenom.trim(),
            age = age,
            poidsKg = poidsKg,
            tailleCm = tailleCm,
            sexe = sexe,
            niveauActivite = activite,
            objectif = objectif,
            caloriesCibles = t.calories,
            proteinesCibles = t.proteines,
            glucidesCibles = t.glucides,
            lipidesCibles = t.lipides,
            onboardingTermine = true,
            tutoTermine = false,
            masseGrassePct = masseGrassePct,
            masseMusculaireKg = masseMusculaireKg,
            eauPct = eauPct
        )
    }

    /** Cibles calculées pour un profil existant, avec sa dépense mesurée si elle est connue. */
    fun targetsFor(user: UserEntity, expenditure: ExpenditureEstimate? = null): NutritionTargets = calculate(
        user.poidsKg, user.tailleCm, user.age, user.sexe, user.niveauActivite, user.objectif, user.masseGrassePct,
        expenditure
    )

    /** Dépense réelle du profil d'après ses pesées, repas et activités (null : pas assez de données). */
    fun measureExpenditure(
        user: UserEntity,
        weighIns: List<DayValue>,
        intake: List<DayValue>,
        sport: List<DayValue>,
        today: LocalDate
    ): ExpenditureEstimate? {
        val bmr = profileBmr(user)
        return ExpenditureEstimator.estimate(bmr, tdee(bmr, user.niveauActivite), weighIns, intake, sport, today)
    }

    /**
     * Sport déjà compris dans l'objectif de base (kcal/jour). Le multiplicateur « modérément actif »
     * contient les séances de la semaine, et la dépense mesurée contient le sport réellement fait :
     * les rajouter en bonus les compterait deux fois. Objectif personnalisé : on ne sait pas ce
     * qu'il contient, donc rien n'est déduit.
     */
    fun includedSportKcal(user: UserEntity, expenditure: ExpenditureEstimate? = null): Int {
        if (user.ciblesPersonnalisees) return 0
        val formula = profileBmr(user) * (user.niveauActivite.multiplicateur - MULTIPLICATEUR_SANS_SPORT)
        if (expenditure == null) return formula.roundToInt()
        val c = expenditure.confidence
        return (c * expenditure.averageSportKcal + (1 - c) * formula).roundToInt()
    }

    /** Bonus sport du jour : seulement ce qui dépasse le sport déjà compris dans l'objectif. */
    fun sportBonus(activityKcal: Int, includedKcal: Int, partPct: Int): Int =
        (max(0, activityKcal - includedKcal) * partPct / 100.0).roundToInt()

    private fun profileBmr(user: UserEntity): Double = bestBmr(
        user.poidsKg, user.tailleCm, user.age, user.sexe, user.masseGrassePct?.takeIf { it in MASSE_GRASSE_RANGE }
    )

    /**
     * Recalcule les cibles d'un profil (ex. après une nouvelle pesée), sauf si l'utilisateur
     * a choisi des cibles personnalisées.
     */
    fun recompute(user: UserEntity, expenditure: ExpenditureEstimate? = null): UserEntity {
        if (user.ciblesPersonnalisees) return user
        val t = targetsFor(user, expenditure)
        return user.copy(
            caloriesCibles = t.calories,
            proteinesCibles = t.proteines,
            glucidesCibles = t.glucides,
            lipidesCibles = t.lipides
        )
    }

    /**
     * Estimation hors-ligne des calories d'une activité, repos déduit : (MET − 1) × poids × durée.
     * 1 MET est la dépense au repos, déjà comptée dans le métabolisme de base.
     */
    fun estimateActivityKcal(sport: SportType, intensite: Intensite, dureeMin: Int, poidsKg: Double): Int =
        ((sport.met(intensite) - 1.0) * poidsKg * dureeMin / 60.0).roundToInt()

    /** Indice de masse corporelle. */
    fun imc(poidsKg: Double, tailleCm: Int): Double {
        val m = tailleCm / 100.0
        return if (m > 0) poidsKg / (m * m) else 0.0
    }

    fun imcCategorie(imc: Double): String = when {
        imc <= 0.0 -> "—"
        imc < 18.5 -> "Insuffisance pondérale"
        imc < 25.0 -> "Corpulence normale"
        imc < 30.0 -> "Surpoids"
        else -> "Obésité"
    }
}
