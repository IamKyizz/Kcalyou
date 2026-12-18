package com.kyizz.kcalyou.ui.mascot

import com.kyizz.kcalyou.ui.MainUiState
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.util.now
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Discours de Pierrot dans sa bulle : des répliques qui dépendent de l'état de l'objectif du jour
 * (calories restantes, pourcentage, protéines, dépassement, bonus sport, série…).
 */
object PierrotSpeech {

    fun lines(state: MainUiState, now: LocalTime = LocalDateTime.now().time): List<String> {
        val user = state.user ?: return listOf("Salut, moi c'est ${Pierrot.NAME} !")
        val target = state.effectiveTarget
        val consumed = state.totals.calories
        val remaining = target - consumed
        val over = -remaining
        val pct = if (target > 0) (consumed * 100f / target).roundToInt() else 0
        val proteinLeft = user.proteinesCibles - state.totals.proteines
        val hour = now.hour
        val lines = mutableListOf<String>()

        if (!state.isViewingToday) {
            lines += "Ce jour-là : ${formatKcal(consumed)} / ${formatKcal(target)} kcal ($pct %)."
            lines += Pierrot.phrases(state.pierrotMood, state.streakDays)
            return lines
        }

        when (state.pierrotMood) {
            PierrotMood.SOMMEIL -> {
                lines += "Zzz… je dors encore. Un petit-déjeuner pour me réveiller ?"
                lines += "Au programme aujourd'hui : ${formatKcal(target)} kcal. On s'y met quand tu veux !"
                lines += "Je garde un œil fermé… et l'autre aussi. Réveille-moi avec ton premier repas."
            }
            PierrotMood.RYTHME -> {
                lines += "Encore ${formatKcal(remaining)} kcal à manger aujourd'hui."
                lines += "Tu en es à $pct % de ton objectif, on garde le rythme."
                if (proteinLeft > 20) lines += "Il te reste $proteinLeft g de protéines à trouver 🍗"
                lines += when {
                    hour < 11 -> "Un bon petit-déj, et la journée démarre du bon pied."
                    hour < 15 -> "Pense à un vrai déjeuner pour tenir jusqu'au soir."
                    hour < 19 -> "Un petit creux ? Tu as encore de la marge pour un goûter."
                    else -> "Pour ce soir, il te reste ${formatKcal(remaining)} kcal pour le dîner."
                }
            }
            PierrotMood.OBJECTIF -> {
                lines += "Objectif atteint : ${formatKcal(consumed)} / ${formatKcal(target)} kcal. Je brille ! ✨"
                lines += if (remaining > 15) {
                    "Il reste $remaining kcal : un fruit et c'est parfait."
                } else {
                    "Pile dans la cible, ne change rien !"
                }
                if (proteinLeft > 15) lines += "Petit bonus : encore $proteinLeft g de protéines et c'est le sans-faute."
            }
            PierrotMood.LEGER_EXCES -> {
                lines += "+${formatKcal(over)} kcal… ouh là, ça commence à peser 😅"
                lines += "Rien de grave : on mange un peu plus léger au prochain repas."
                lines += "Une petite marche et on n'en parle plus."
            }
            PierrotMood.GROS_EXCES -> {
                lines += "+${formatKcal(over)} kcal ! Je suis en fusion 🌋"
                lines += "Grrr… on se calme : de l'eau, des légumes, et demain on repart."
                lines += "Un peu de sport ? Ça me refroidirait un peu."
            }
            PierrotMood.FAIM -> {
                if (consumed == 0) {
                    lines += "Tu n'as encore rien mangé aujourd'hui… je m'effrite."
                    lines += "Un vrai repas me ferait du bien. Et à toi aussi !"
                } else {
                    lines += "Seulement $pct % de ton objectif… il te manque ${formatKcal(remaining)} kcal."
                    lines += "Je manque d'énergie, un repas complet me ferait du bien."
                    if (proteinLeft > 20) lines += "Il te manque aussi $proteinLeft g de protéines 🍗"
                }
            }
            PierrotMood.INACTIF -> {
                lines += "Hé… tu m'as oublié ? Je prends la poussière."
                lines += "Note un repas et je me dépoussière !"
                lines += "La mousse pousse sur moi… raconte-moi ce que tu manges."
            }
            PierrotMood.STREAK -> {
                lines += "${state.streakDays} jours de suite dans la cible, indestructible 💎"
                lines += if (remaining > 0) {
                    "Encore ${formatKcal(remaining)} kcal et la série continue."
                } else {
                    "Série en cours : rien ne m'arrête !"
                }
            }
        }

        if (state.bonusKcal > 0) {
            lines += "Ton sport t'a offert +${formatKcal(state.bonusKcal)} kcal 💪 Mange sans culpabiliser."
        }
        if (abs(remaining) <= 15 && consumed > 0 && state.pierrotMood != PierrotMood.OBJECTIF) {
            lines.add(0, "Pile dans la cible, bravo ! 🎯")
        }
        // Petit mot de saison (Noël, Pâques, été…) en deuxième réplique
        PierrotSeason.forDate(LocalDate.now())?.let { lines.add(minOf(1, lines.size), it.greeting) }
        return lines.distinct()
    }
}
