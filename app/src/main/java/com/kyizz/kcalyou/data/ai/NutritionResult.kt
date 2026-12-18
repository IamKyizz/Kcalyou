package com.kyizz.kcalyou.data.ai

import org.json.JSONException
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Résultat nutritionnel renvoyé par l'IA, au format strict :
 * {"nom": String, "calories": Int, "proteines": Int, "lipides": Int, "glucides": Int}
 */
data class NutritionResult(
    val nom: String,
    val calories: Int,
    val proteines: Int,
    val lipides: Int,
    val glucides: Int
) {
    companion object {
        /** Valeur de "nom" que l'IA doit renvoyer si aucun aliment n'est identifiable. */
        const val NOT_FOOD_MARKER = "INCONNU"

        private const val MAX_CALORIES = 10_000
        private const val MAX_GRAMMES = 1_000
        private const val MAX_NOM = 60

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

            return NutritionResult(
                nom = nom.ifBlank { "Repas" }
                    .replaceFirstChar { it.uppercaseChar() }
                    .take(MAX_NOM),
                calories = readInt(json, "calories").coerceIn(0, MAX_CALORIES),
                proteines = readInt(json, "proteines").coerceIn(0, MAX_GRAMMES),
                lipides = readInt(json, "lipides").coerceIn(0, MAX_GRAMMES),
                glucides = readInt(json, "glucides").coerceIn(0, MAX_GRAMMES)
            )
        }

        /** Lit un entier tolérant : 12, 12.6, "12", "12,5 g" → arrondi à l'entier. */
        private fun readInt(json: JSONObject, key: String): Int {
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
            return number.roundToInt()
        }
    }
}
