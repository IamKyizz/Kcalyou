package com.kyizz.kcalyou.data.ai

import org.json.JSONException
import org.json.JSONObject
import kotlin.math.roundToInt

/** Données envoyées à l'IA pour estimer une activité. */
data class ActivityEstimateRequest(
    val sportLabel: String,
    val description: String?,
    val dureeMin: Int,
    val intensiteLabel: String,
    val sexeLabel: String,
    val age: Int,
    val poidsKg: Double,
    val tailleCm: Int,
    val masseGrassePct: Double?,
    val masseMusculaireKg: Double?
)

/** Réponse de l'IA : {"nom": String, "calories": Int}. */
data class ActivityEstimate(val nom: String, val calories: Int) {
    companion object {
        private const val MAX_KCAL = 5_000

        fun parse(raw: String): ActivityEstimate {
            val json = try {
                JSONObject(NutritionResult.cleanJson(raw))
            } catch (e: JSONException) {
                throw GeminiException.InvalidResponse("JSON illisible", e)
            }
            val nom = json.optString("nom").trim()
            if (nom.equals(NutritionResult.NOT_FOOD_MARKER, ignoreCase = true)) {
                throw GeminiException.NotActivity()
            }
            val calories = when (val v = json.opt("calories")) {
                is Number -> v.toDouble().roundToInt()
                is String -> v.filter { it.isDigit() || it == '.' }.toDoubleOrNull()?.roundToInt()
                else -> null
            } ?: throw GeminiException.InvalidResponse("champ \"calories\" manquant")
            return ActivityEstimate(
                nom = nom.ifBlank { "Activité" }.replaceFirstChar { it.uppercaseChar() }.take(40),
                calories = calories.coerceIn(0, MAX_KCAL)
            )
        }
    }
}
