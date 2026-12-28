package com.kyizz.kcalyou.ui.mascot

import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.UserEntity
import com.kyizz.kcalyou.ui.MainUiState
import com.kyizz.kcalyou.ui.components.formatKcal
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Discours de Pierrot dans sa bulle. L'ordre compte, car les répliques défilent :
 *  1. où en est la journée (humeur, calories restantes) ;
 *  2. le petit mot de saison ;
 *  3. ce qui est propre à l'utilisateur : dernier repas, macros, repas oublié, sport, semaine… ;
 *  4. une réplique d'ambiance.
 *
 * Pierrot décrit les chiffres tels qu'ils sont : il ne félicite pas une journée à moitié notée et ne
 * propose jamais de « rattraper » un repas par du sport ou en sautant le suivant.
 */
object PierrotSpeech {

    fun lines(
        state: MainUiState,
        now: LocalTime = LocalTime.now(),
        today: LocalDate = LocalDate.now()
    ): List<String> {
        val user = state.user ?: return listOf("Salut, moi c'est ${Pierrot.NAME} !")
        val day = Day(state, user, now)
        if (!state.isViewingToday) return pastDay(day).distinct()

        val lines = status(day).toMutableList()
        PierrotSeason.forDate(today)?.let { lines.add(minOf(1, lines.size), it.greeting) }
        lines += meals(day)
        lines += macros(day)
        lines += sport(day)
        lines += week(day)
        lines += weight(day)
        lines += Pierrot.phrases(state.pierrotMood, state.streakDays).take(1)
        return lines.distinct()
    }

    /** Les chiffres du jour, calculés une seule fois. */
    private class Day(val state: MainUiState, val user: UserEntity, now: LocalTime) {
        val hour = now.hour
        val target = state.effectiveTarget
        val consumed = state.totals.calories
        val remaining = target - consumed
        val pct = if (target > 0) (consumed * 100f / target).roundToInt() else 0
        val meals: List<MealEntity> = state.mealsByType.values.flatten()
        val proteinLeft = user.proteinesCibles - state.totals.proteines

        fun has(type: MealType) = state.mealsByType[type].orEmpty().isNotEmpty()
    }

    // ------------------------------------------------------------------ Où en est la journée

    private fun status(day: Day): List<String> = with(day) {
        val over = formatKcal(-remaining)
        when (state.pierrotMood) {
            PierrotMood.SOMMEIL -> listOf(
                "Au programme : ${formatKcal(target)} kcal, dont ${user.proteinesCibles} g de protéines. Je me réveille avec ton premier repas."
            )
            PierrotMood.INACTIF -> listOf(
                "Rien de noté depuis un moment… je prends la poussière. On reprend au prochain repas, sans rattraper le retard ?"
            )
            PierrotMood.FAIM -> if (consumed == 0) {
                listOf("Aucun repas noté aujourd'hui. Pas encore mangé, ou juste oublié de me le dire ?")
            } else {
                listOf(
                    "Seulement ${formatKcal(consumed)} kcal notées ($pct %). Si tu as oublié un repas, ajoute-le. Sinon, mange un vrai dîner."
                )
            }
            PierrotMood.RYTHME -> listOf(remainingLine(day))
            PierrotMood.STREAK -> listOf(
                "${state.streakDays} jours de suite dans la cible 💎",
                if (remaining > 0) remainingLine(day) else "${formatKcal(consumed)} kcal, la cible est là. Rien à ajouter."
            )
            PierrotMood.OBJECTIF -> listOf(
                if (remaining > 100) {
                    "Tu es dans la zone : ${formatKcal(consumed)} sur ${formatKcal(target)} kcal. Il reste un peu de place si tu as encore faim."
                } else {
                    "Pile dans la zone : ${formatKcal(consumed)} sur ${formatKcal(target)} kcal ✨"
                }
            )
            PierrotMood.LEGER_EXCES -> listOf(
                if (user.objectif == Objectif.PRISE) {
                    "+$over kcal au-dessus de la cible. En prise de poids, ce petit écart ne me fait pas trembler."
                } else {
                    "+$over kcal au-dessus de la cible. C'est l'épaisseur de l'erreur d'estimation, pas un drame."
                }
            )
            PierrotMood.GROS_EXCES -> listOf(
                "+$over kcal aujourd'hui, je chauffe 🌋",
                "Une grosse journée ne décide de rien : c'est la moyenne de la semaine qui compte. Demain, on mange normalement."
            )
        }
    }

    private fun remainingLine(day: Day): String = with(day) {
        val left = formatKcal(remaining)
        when {
            hour < 11 -> "Il te reste $left kcal pour le reste de la journée."
            hour < 15 && !has(MealType.DEJEUNER) -> "Il te reste $left kcal, déjeuner compris."
            hour < 18 -> "Il te reste $left kcal pour ${if (has(MealType.GOUTER)) "le dîner" else "le goûter et le dîner"}."
            !has(MealType.DINER) -> "Il te reste $left kcal pour le dîner."
            else -> "$pct % de ta cible après le dîner, il reste $left kcal. Pas d'obligation de les finir si tu n'as plus faim."
        }
    }

    // ------------------------------------------------------------------ Les repas du jour

    private fun meals(day: Day): List<String> = with(day) {
        val lines = mutableListOf<String>()
        meals.maxByOrNull { it.timestamp }?.let { lines += lastMealLine(it, target) }

        // Repas principal absent alors que l'heure est passée et que d'autres sont notés.
        if (consumed > 0) {
            if (hour >= 15 && !has(MealType.DEJEUNER)) {
                lines += "Je ne vois pas de déjeuner. S'il a existé, ajoute-le : sans lui, mes chiffres sont faux."
            } else if (hour >= 21 && !has(MealType.DINER)) {
                lines += "Pas de dîner noté pour l'instant. Oubli ou pas encore passé à table ?"
            }
        }
        val biggest = meals.maxByOrNull { it.calories }
        if (biggest != null && meals.size >= 3 && biggest.calories > consumed * 0.5f) {
            lines += "« ${biggest.nom} » pèse à lui seul ${biggest.calories * 100 / consumed} % de ta journée."
        }
        lines
    }

    private fun lastMealLine(meal: MealEntity, target: Int): String {
        val kcal = formatKcal(meal.calories)
        val share = if (target > 0) meal.calories * 100 / target else 0
        val macroKcal = meal.proteines * 4 + meal.glucides * 4 + meal.lipides * 9
        return when {
            meal.proteines >= 30 -> "« ${meal.nom} » : ${meal.proteines} g de protéines d'un coup. Ça, c'est du granit 💪"
            share >= 45 -> "« ${meal.nom} », $kcal kcal : presque la moitié de ta journée dans une assiette."
            macroKcal > 0 && meal.lipides * 9 > macroKcal * 0.55f ->
                "« ${meal.nom} » : plus de la moitié de l'énergie vient des lipides (${meal.lipides} g)."
            meal.momentRepas == MealType.PETIT_DEJ && meal.proteines < 10 && meal.calories > 150 ->
                "« ${meal.nom} » : ${meal.proteines} g de protéines. Un œuf ou un yaourt avec, et ça tient mieux jusqu'à midi."
            meal.calories < 150 -> "« ${meal.nom} », $kcal kcal : un petit caillou dans la journée."
            else -> "Dernier repas : « ${meal.nom} », $kcal kcal, soit $share % de ta cible."
        }
    }

    // ------------------------------------------------------------------ Les macros

    private fun macros(day: Day): List<String> = with(day) {
        if (consumed == 0) return emptyList()
        val lines = mutableListOf<String>()
        val t = state.totals
        when {
            proteinLeft <= 0 -> lines += "Protéines : ${t.proteines} g sur ${user.proteinesCibles}, c'est fait 🍗"
            // Cible déjà dépassée : on ne pousse pas à manger plus pour cocher les protéines.
            hour >= 14 && proteinLeft > 10 && remaining > 0 -> lines += "Il manque $proteinLeft g de protéines : ${proteinIdea(proteinLeft)}."
        }
        val fatOver = t.lipides - user.lipidesCibles
        if (fatOver > 10) {
            lines += "Lipides : $fatOver g au-dessus du repère. Souvent, c'est l'huile, le fromage ou la sauce."
        }
        val carbsLeft = user.glucidesCibles - t.glucides
        if (hour >= 18 && remaining > 300 && t.glucides < user.glucidesCibles * 0.5f) {
            lines += "Peu de glucides aujourd'hui : il en reste $carbsLeft g. Pâtes, riz ou pommes de terre ont leur place ce soir."
        }
        lines
    }

    private fun proteinIdea(grams: Int): String = when {
        grams <= 15 -> "deux œufs ou un yaourt grec suffisent"
        grams <= 30 -> "une boîte de thon ou 100 g de poulet font le job"
        grams <= 60 -> "150 g de poulet et un skyr, ou du tofu avec des lentilles"
        else -> "ça fait beaucoup pour un seul repas, vise-en la moitié"
    }

    // ------------------------------------------------------------------ Sport, semaine, poids

    private fun sport(day: Day): List<String> = with(day) {
        val activity = state.activities.maxByOrNull { it.calories } ?: return emptyList()
        val done = "${activity.nom}, ${activity.dureeMin} min"
        listOf(
            when {
                state.bonusKcal > 0 -> "$done : plus que ton sport habituel, donc +${formatKcal(state.bonusKcal)} kcal sur ta cible du jour."
                state.settings.bonusActivite -> "$done, bien joué 💪 C'est déjà compris dans ta cible, je ne le compte pas deux fois."
                else -> "$done, bien joué 💪"
            }
        )
    }

    private fun week(day: Day): List<String> = with(day) {
        val logged = state.week.filter { it.hasMeals && it.date < state.today }
        val base = user.caloriesCibles
        if (logged.size < 3 || base <= 0) return emptyList()
        val average = logged.map { it.calories }.average().roundToInt()
        val gap = average - base
        listOf(
            when {
                gap > base * 0.1f -> "Cette semaine, tu tournes à ${formatKcal(average)} kcal par jour, ${formatKcal(gap)} au-dessus de ta cible."
                gap < -base * 0.1f -> "Cette semaine, tu tournes à ${formatKcal(average)} kcal par jour, ${formatKcal(-gap)} sous ta cible. Tout est bien noté ?"
                else -> "Moyenne de la semaine : ${formatKcal(average)} kcal par jour. Stable comme un menhir."
            }
        )
    }

    private fun weight(day: Day): List<String> = with(day) {
        val estimate = state.expenditure
            ?: return if (state.measurements.none { it.dateJour >= state.today.minusDays(10).toString() }) {
                listOf("Ta dernière pesée date un peu. Avec 2 ou 3 par semaine, je peux mesurer ta vraie dépense ⚖️")
            } else {
                emptyList()
            }
        // Tendance encore noyée dans le bruit des pesées : rien à en dire.
        if (estimate.confidence < 0.5) return emptyList()
        val perWeek = estimate.kgPerWeek
        val trend = "${if (perWeek > 0) "+" else "−"}${"%.1f".format(abs(perWeek))} kg par semaine"
        listOf(
            when (user.objectif) {
                Objectif.PERTE -> when {
                    perWeek < -user.poidsKg * 0.01 -> "Tendance : $trend. C'est rapide : mange un peu plus pour garder ton muscle."
                    perWeek <= -0.1 -> "Tendance : $trend. La pente est bonne."
                    else -> "Tendance : $trend. Ça ne descend pas encore : vérifie les petits à-côtés, sauces et boissons."
                }
                Objectif.MAINTIEN -> if (abs(perWeek) < 0.2) {
                    "Ton poids ne bouge pas, exactement ce que tu voulais. Un vrai rocher."
                } else {
                    "Tendance : $trend, alors que tu vises le maintien. Je garde un œil dessus."
                }
                Objectif.PRISE -> when {
                    perWeek > user.poidsKg * 0.005 -> "Tendance : $trend. C'est un peu rapide pour ne prendre que du muscle."
                    perWeek >= 0.1 -> "Tendance : $trend. La montagne se construit."
                    else -> "Tendance : $trend. Pour prendre du poids, il faut manger un peu plus que ça."
                }
            }
        )
    }

    // ------------------------------------------------------------------ Un autre jour

    private fun pastDay(day: Day): List<String> = with(day) {
        if (consumed == 0) return listOf("Rien de noté ce jour-là. Un trou dans ma mémoire de pierre.")
        val lines = mutableListOf("Ce jour-là : ${formatKcal(consumed)} sur ${formatKcal(target)} kcal ($pct %).")
        meals.maxByOrNull { it.calories }?.let {
            lines += "Le plus gros morceau : « ${it.nom} », ${formatKcal(it.calories)} kcal."
        }
        lines += "Protéines : ${state.totals.proteines} g sur ${user.proteinesCibles}."
        state.activities.maxByOrNull { it.calories }?.let { lines += "Côté sport : ${it.nom}, ${it.dureeMin} min." }
        lines
    }
}
