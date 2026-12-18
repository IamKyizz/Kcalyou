package com.kyizz.kcalyou.util

import kotlinx.datetime.LocalTime
import kotlin.math.abs

object Greeting {

    /** Message d'en-tête chaleureux selon l'heure ("Bonjour Hugo", "Bon appétit Hugo"…). */
    fun title(prenom: String, time: LocalTime): String {
        val nom = prenom.trim()
        val minutes = time.hour * 60 + time.minute
        val base = when (minutes) {
            in 5 * 60 until 11 * 60 -> "Bonjour"
            in 11 * 60 until 14 * 60 -> "Bon appétit"
            in 14 * 60 until 16 * 60 -> "Bon après-midi"
            in 16 * 60 until 18 * 60 -> "L'heure du goûter"
            in 18 * 60 until 19 * 60 + 30 -> "Bonsoir"
            in 19 * 60 + 30 until 21 * 60 + 30 -> "Bon appétit"
            in 21 * 60 + 30 until 24 * 60 -> return if (nom.isEmpty()) "Bien mangé ?" else "Bien mangé, $nom ?"
            else -> "Bonne nuit"
        }
        return when {
            nom.isEmpty() -> base
            base == "L'heure du goûter" -> "$base, $nom"
            else -> "$base $nom"
        }
    }

    /** Sous-titre motivant selon l'avancement calorique de la journée affichée. */
    fun subtitle(consumed: Int, target: Int, isToday: Boolean): String {
        if (target <= 0) return ""
        val ratio = consumed.toFloat() / target
        val ecart = abs(target - consumed)
        return when {
            consumed == 0 && isToday -> "Prêt pour la journée ? Ajoute ton premier repas."
            consumed == 0 -> "Aucun repas enregistré ce jour-là."
            ratio < 0.85f -> if (isToday) "Encore $ecart kcal pour atteindre ton objectif" else "$ecart kcal sous l'objectif ce jour-là"
            ratio <= 1.10f -> "Objectif atteint, bravo ! 🎉"
            else -> "Objectif dépassé de $ecart kcal"
        }
    }
}
