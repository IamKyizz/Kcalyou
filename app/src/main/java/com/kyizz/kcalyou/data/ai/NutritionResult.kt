package com.kyizz.kcalyou.data.ai

import org.json.JSONException
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Résultat nutritionnel d'un repas. L'IA renvoie le détail par aliment :
 * {"aliments": [{"nom", "quantite_g", "calories", "proteines", "lipides", "glucides", "alcool"}], "nom"}
 * et c'est l'application qui additionne : un modèle de langage est mauvais en calcul mental, et un
 * total demandé d'un bloc tend vers le « repas moyen ».
 */
data class NutritionResult(
    val nom: String,
    val calories: Int,
    val proteines: Int,
    val lipides: Int,
    val glucides: Int,
    /** Portions retenues par l'IA : "Riz cuit 180 g · Poulet 130 g". */
    val portions: String? = null
) {
    companion object {
        /** Valeur de "nom" que l'IA doit renvoyer si aucun aliment n'est identifiable. */
        const val NOT_FOOD_MARKER = "INCONNU"

        private const val MAX_CALORIES = 10_000
        private const val MAX_GRAMMES = 1_000
        private const val MAX_NOM = 60

        /** Écart toléré entre calories annoncées et macros (fibres, arrondis des tables). */
        private const val MAX_GAP_KCAL = 25.0
        private const val MAX_GAP_SHARE = 0.2

        /**
         * Retire d'éventuelles balises markdown (```json … ```) ou du texte parasite autour
         * de l'objet JSON et ne garde que le contenu entre la première "{" et la dernière "}".
         */
        fun cleanJson(raw: String): String {
            val withoutFences = raw
                .replace(Regex("```(?:json|JSON)?"), "")
                .replace("`", "")
                .trim()
            val start = withoutFences.indexOf('{')
            val end = withoutFences.lastIndexOf('}')
            if (start == -1 || end <= start) {
                throw GeminiException.InvalidResponse("aucun objet JSON trouvé")
            }
            return withoutFences.substring(start, end + 1)
        }

        /** Nettoie puis parse la réponse texte du modèle. */
        fun parse(raw: String): NutritionResult {
            val json = try {
                JSONObject(cleanJson(raw))
            } catch (e: JSONException) {
                throw GeminiException.InvalidResponse("JSON illisible", e)
            }

            val nom = json.optString("nom").trim().trim('"')
            if (nom.equals(NOT_FOOD_MARKER, ignoreCase = true)) {
                throw GeminiException.NotFood()
            }

            val foods = json.optJSONArray("aliments")
                ?.let { array -> (0 until array.length()).mapNotNull(array::optJSONObject) }
                .orEmpty()
                .map(::readFood)
            if (foods.isNotEmpty()) {
                return NutritionResult(
                    nom = cleanNom(nom),
                    calories = foods.sumOf { it.calories }.roundToInt().coerceIn(0, MAX_CALORIES),
                    proteines = foods.sumOf { it.proteines }.roundToInt().coerceIn(0, MAX_GRAMMES),
                    lipides = foods.sumOf { it.lipides }.roundToInt().coerceIn(0, MAX_GRAMMES),
                    glucides = foods.sumOf { it.glucides }.roundToInt().coerceIn(0, MAX_GRAMMES),
                    portions = foods.filter { it.nom.isNotEmpty() && it.grammes >= 1 }
                        .joinToString(" · ") { "${it.nom} ${it.grammes.roundToInt()} g" }
                        .ifEmpty { null }
                )
            }

            // Réponse sans détail : on accepte encore un total global.
            return NutritionResult(
                nom = cleanNom(nom),
                calories = readInt(json, "calories").coerceIn(0, MAX_CALORIES),
                proteines = readInt(json, "proteines").coerceIn(0, MAX_GRAMMES),
                lipides = readInt(json, "lipides").coerceIn(0, MAX_GRAMMES),
                glucides = readInt(json, "glucides").coerceIn(0, MAX_GRAMMES)
            )
        }

        private fun cleanNom(nom: String): String =
            nom.ifBlank { "Repas" }.replaceFirstChar { it.uppercaseChar() }.take(MAX_NOM)

        private class Food(
            val nom: String,
            val grammes: Double,
            val calories: Double,
            val proteines: Double,
            val lipides: Double,
            val glucides: Double
        )

        private fun readFood(json: JSONObject): Food {
            val proteines = readNumber(json, "proteines")
            val lipides = readNumber(json, "lipides")
            val glucides = readNumber(json, "glucides")
            val alcool = if (json.isNull("alcool")) 0.0 else readNumber(json, "alcool")
            val declared = readNumber(json, "calories")
            // Calories et macros incohérentes : on se fie aux macros.
            val fromMacros = proteines * 4 + glucides * 4 + lipides * 9 + alcool * 7
            val gap = abs(declared - fromMacros)
            val coherent = gap <= MAX_GAP_KCAL || gap <= fromMacros * MAX_GAP_SHARE
            return Food(
                nom = json.optString("nom").trim().replaceFirstChar { it.uppercaseChar() },
                grammes = if (json.isNull("quantite_g")) 0.0 else readNumber(json, "quantite_g"),
                calories = if (coherent) declared else fromMacros,
                proteines = proteines,
                lipides = lipides,
                glucides = glucides
            )
        }

        private fun readInt(json: JSONObject, key: String): Int = readNumber(json, key).roundToInt()

        /** Lit un nombre tolérant : 12, 12.6, "12", "12,5 g". */
        private fun readNumber(json: JSONObject, key: String): Double {
            val value = json.opt(key)
            val number: Double? = when (value) {
                is Number -> value.toDouble()
                is String -> value
                    .replace(',', '.')
                    .filter { it.isDigit() || it == '.' }
                    .toDoubleOrNull()
                else -> null
            }
            if (number == null || number.isNaN()) {
                throw GeminiException.InvalidResponse("champ \"$key\" manquant ou invalide")
            }
            return number.coerceAtLeast(0.0)
        }
    }
}
