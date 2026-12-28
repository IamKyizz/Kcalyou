package com.kyizz.kcalyou.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Analyse nutritionnelle multimodale (photo, texte, audio) via l'API REST officielle Gemini
 * (endpoint generateContent de generativelanguage.googleapis.com).
 *
 * La réponse est contrainte en JSON par :
 *  - une systemInstruction stricte,
 *  - responseMimeType = application/json + responseSchema,
 *  - puis nettoyée / validée par [NutritionResult.parse].
 */
class GeminiNutritionService(
    /** Lue à chaque appel : la clé peut être ajoutée ou remplacée pendant que l'app tourne. */
    private val apiKey: () -> String,
    private val models: List<String> = MODEL_CANDIDATES,
    private val client: OkHttpClient = defaultClient()
) {

    companion object {
        /**
         * Modèle multimodal principal. gemini-2.5-flash n'est plus ouvert aux nouvelles clés API
         * (HTTP 404 "no longer available to new users").
         */
        const val MODEL_NAME = "gemini-3.5-flash-lite"

        /**
         * Modèles essayés dans l'ordre (les plus fiables d'abord, testés le 19/11/2026).
         * Si l'un est retiré (404), saturé (503), hors quota (429) ou trop lent, l'app bascule
         * automatiquement sur le suivant, puis retient celui qui a répondu.
         */
        val MODEL_CANDIDATES = listOf(
            MODEL_NAME,
            "gemini-3.1-flash-lite",
            "gemini-3.5-flash",
            "gemini-3.8-flash"
        )

        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /** Délai maximal par modèle avant de basculer sur le suivant. */
        private const val PER_MODEL_TIMEOUT_S = 45L

        val SYSTEM_INSTRUCTION = """
            Tu es un nutritionniste expert chargé de MESURER la valeur nutritionnelle d'un repas
            à partir d'une photo, d'une description écrite ou d'un message vocal en français.

            NEUTRALITÉ (le plus important) :
            - Donne la valeur la plus probable, jamais une valeur « raisonnable », rassurante ou moyenne.
            - Un repas n'a pas de total attendu : 40 kcal pour un café au lait et 2500 kcal pour un
              gros fast-food sont des réponses normales.
            - Ne ramène pas une grosse portion vers une portion moyenne, ni une petite vers le haut.
              L'erreur fréquente est de sous-estimer les grandes assiettes.

            MÉTHODE, aliment par aliment :
            1. Liste dans "aliments" chaque aliment et boisson, séparément. N'oublie pas ce qui se voit
               mal : huile ou beurre de cuisson, sauce, fromage, sucre, pain, boisson.
               N'ajoute que ce qui est visible, dit, ou nécessaire à la recette.
            2. "quantite_g" : poids réellement mangé en grammes, prêt à consommer (pâtes et riz CUITS).
               La quantité donnée par l'utilisateur prime toujours. Sur une photo, sers-toi des
               objets de taille connue (assiette de 26 cm, couverts, main, canette). Sans indication,
               prends la portion courante de CET aliment en France.
            3. "calories", "proteines", "lipides", "glucides" et "alcool" (grammes d'alcool pur, 0 en
               général) pour cette quantité, d'après les tables CIQUAL / USDA ou l'étiquette si le
               produit est de marque. Glucides hors fibres. Cohérence :
               protéines × 4 + glucides × 4 + lipides × 9 + alcool × 7 ≈ calories.
            4. "nom" : nom court du repas en français (3 à 6 mots), par exemple "Omelette et pain complet".

            RÉPONSE : uniquement un objet JSON pur, sans markdown ni texte autour. Ne calcule pas de
            total, l'application additionne elle-même. Exemple de format :
            {"aliments": [{"nom": "Riz cuit", "quantite_g": 180, "calories": 261, "proteines": 5.2,
            "lipides": 1.4, "glucides": 57, "alcool": 0}], "nom": "Riz nature"}
            Si aucun aliment ni boisson n'est identifiable : {"aliments": [], "nom": "INCONNU"}
        """.trimIndent()

        val ACTIVITY_SYSTEM_INSTRUCTION = """
            Tu es un physiologiste du sport. Tu estimes la dépense énergétique d'une activité physique.

            RÈGLES STRICTES DE RÉPONSE :
            1. Réponds UNIQUEMENT avec un objet JSON pur, sans markdown ni texte autour.
            2. Le JSON contient EXACTEMENT : {"nom": String, "calories": Int}
            3. "nom" : nom court de l'activité en français (2 à 5 mots), par exemple "Footing modéré".
            4. "calories" : kcal NETTES dépensées grâce à l'activité (entier positif), c'est-à-dire en
               PLUS de ce que le corps aurait dépensé au repos : (MET − 1) × poids en kg × durée en h.
               Prends les METs du Compendium of Physical Activities, ajustés selon l'intensité et la
               description.
            5. Donne la valeur la plus probable, sans l'arrondir vers le haut pour encourager. Compte
               les temps de pause d'une séance (musculation, sports collectifs).
            6. Si l'activité décrite n'est pas une activité physique, réponds :
               {"nom": "INCONNU", "calories": 0}
        """.trimIndent()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    // ------------------------------------------------------------------ API publique

    /** Analyse d'une description écrite ("2 œufs au plat et une tranche de pain complet"). */
    suspend fun analyzeText(description: String): NutritionResult {
        val clean = description.trim()
        if (clean.isEmpty()) throw GeminiException.NotFood()
        return generate(
            listOf(textPart("Voici la description du repas par l'utilisateur : \"$clean\". Analyse ce repas."))
        )
    }

    /**
     * Analyse d'une photo de repas (JPEG), avec précisions facultatives de l'utilisateur :
     * [note] écrite et/ou [audioBytes] d'une précision vocale. Tout part dans un seul appel.
     */
    suspend fun analyzeImage(
        jpegBytes: ByteArray,
        note: String? = null,
        audioBytes: ByteArray? = null,
        audioMimeType: String = "audio/mp4"
    ): NutritionResult {
        val parts = mutableListOf(inlineDataPart("image/jpeg", jpegBytes))
        if (audioBytes != null && audioBytes.isNotEmpty()) {
            parts += inlineDataPart(audioMimeType, audioBytes)
        }
        val instruction = buildString {
            append("Identifie tous les aliments visibles sur cette photo, estime les portions et analyse ce repas.")
            val cleanNote = note?.trim().orEmpty()
            if (cleanNote.isNotEmpty()) {
                append(" Précisions écrites de l'utilisateur : \"").append(cleanNote).append("\".")
            }
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                append(" L'utilisateur a aussi enregistré une précision vocale en français : écoute-la.")
            }
            if (cleanNote.isNotEmpty() || (audioBytes != null && audioBytes.isNotEmpty())) {
                append(" Ces précisions (quantités, ingrédients cachés, cuisson, sauce…) priment sur l'estimation visuelle.")
            }
        }
        parts += textPart(instruction)
        return generate(parts)
    }

    /** Analyse d'un message vocal (octets bruts du fichier, M4A/AAC par défaut). */
    suspend fun analyzeAudio(audioBytes: ByteArray, mimeType: String = "audio/mp4"): NutritionResult {
        if (audioBytes.isEmpty()) throw GeminiException.NotFood()
        return generate(
            listOf(
                inlineDataPart(mimeType, audioBytes),
                textPart("L'utilisateur décrit son repas à voix haute en français dans cet enregistrement. Écoute-le attentivement et analyse le repas décrit.")
            )
        )
    }

    /**
     * Estime les calories dépensées pendant une activité physique, en tenant compte du profil
     * (poids, taille, âge, sexe, composition corporelle si connue).
     */
    suspend fun estimateActivity(request: ActivityEstimateRequest): ActivityEstimate {
        val prompt = buildString {
            append("Activité : ").append(request.sportLabel).append(". ")
            request.description?.trim()?.takeIf { it.isNotEmpty() }?.let {
                append("Description de l'utilisateur : \"").append(it).append("\". ")
            }
            append("Durée : ").append(request.dureeMin).append(" minutes. ")
            append("Intensité ressentie : ").append(request.intensiteLabel).append(". ")
            append("Profil : ").append(request.sexeLabel).append(", ").append(request.age).append(" ans, ")
            append(request.poidsKg).append(" kg, ").append(request.tailleCm).append(" cm")
            request.masseGrassePct?.let { append(", masse grasse ").append(it).append(" %") }
            request.masseMusculaireKg?.let { append(", masse musculaire ").append(it).append(" kg") }
            append(". Estime les calories dépensées pendant cette activité.")
        }
        return generate(
            listOf(textPart(prompt)),
            ACTIVITY_SYSTEM_INSTRUCTION,
            objectSchema("nom" to "STRING", "calories" to "INTEGER"),
            ActivityEstimate::parse
        )
    }

    /** Teste une clé en listant les modèles : ne consomme aucun quota d'analyse. */
    suspend fun checkKey(key: String): ApiKeyCheck {
        val request = Request.Builder()
            .url("$BASE_URL?pageSize=1")
            .header("x-goog-api-key", key)
            .build()
        val (code, body) = try {
            client.newCall(request).await()
        } catch (_: IOException) {
            return ApiKeyCheck.UNVERIFIED // hors ligne ou trop lent : la clé n'est pas en cause
        }
        return when {
            code in 200..299 -> ApiKeyCheck.VALID
            mapHttpError(code, body, "") is GeminiException.InvalidApiKey -> ApiKeyCheck.REFUSED
            else -> ApiKeyCheck.UNVERIFIED
        }
    }

    // ------------------------------------------------------------------ Requête

    private fun textPart(text: String) = JSONObject().put("text", text)

    private fun inlineDataPart(mimeType: String, bytes: ByteArray) = JSONObject().put(
        "inlineData",
        JSONObject()
            .put("mimeType", mimeType)
            .put("data", Base64.getEncoder().encodeToString(bytes))
    )

    /** Schéma JSON d'objet à champs typés (STRING / INTEGER), tous obligatoires. */
    private fun objectSchema(vararg fields: Pair<String, String>): JSONObject {
        val properties = JSONObject()
        fields.forEach { (name, type) -> properties.put(name, JSONObject().put("type", type)) }
        val names = JSONArray(fields.map { it.first })
        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", properties)
            .put("required", names)
            .put("propertyOrdering", names)
    }

    /** Les aliments d'abord, le nom ensuite : le modèle détaille avant de conclure. */
    private val mealSchema: JSONObject
        get() {
            val food = objectSchema(
                "nom" to "STRING", "quantite_g" to "NUMBER", "calories" to "NUMBER", "proteines" to "NUMBER",
                "lipides" to "NUMBER", "glucides" to "NUMBER", "alcool" to "NUMBER"
            )
            val names = JSONArray(listOf("aliments", "nom"))
            return JSONObject()
                .put("type", "OBJECT")
                .put(
                    "properties",
                    JSONObject()
                        .put("aliments", JSONObject().put("type", "ARRAY").put("items", food))
                        .put("nom", JSONObject().put("type", "STRING"))
                )
                .put("required", names)
                .put("propertyOrdering", names)
        }

    private fun buildRequestBody(parts: List<JSONObject>, systemInstruction: String, schema: JSONObject): String {
        return JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(textPart(systemInstruction)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray(parts))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", schema)
            )
            .toString()
    }

    /** Dernier modèle ayant répondu : essayé en premier lors des analyses suivantes. */
    @Volatile
    private var preferredModel: String? = null

    private suspend fun generate(parts: List<JSONObject>): NutritionResult =
        generate(parts, SYSTEM_INSTRUCTION, mealSchema, NutritionResult::parse)

    private suspend fun <T> generate(
        parts: List<JSONObject>,
        systemInstruction: String,
        schema: JSONObject,
        parse: (String) -> T
    ): T {
        val key = apiKey()
        if (key.isBlank()) throw GeminiException.MissingApiKey()
        if (models.isEmpty()) throw GeminiException.ModelNotFound("aucun modèle configuré")

        val body = withContext(Dispatchers.Default) { buildRequestBody(parts, systemInstruction, schema) }
        val ordered = preferredModel
            ?.takeIf { it in models }
            ?.let { listOf(it) + (models - it) }
            ?: models

        var lastError: Exception? = null
        for ((index, model) in ordered.withIndex()) {
            try {
                val text = callModel(model, body, key)
                val result = withContext(Dispatchers.Default) { parse(text) }
                preferredModel = model
                return result
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (!isFallbackWorthy(e)) throw e
                lastError = e
                if (preferredModel == model) preferredModel = null
                // Petite pause avant le modèle suivant pour ne pas enchaîner les erreurs de charge.
                if (index < ordered.lastIndex) delay(400)
            }
        }
        throw when (val e = lastError) {
            is InterruptedIOException -> GeminiException.ServerUnavailable()
            is Exception -> e
            else -> GeminiException.ServerUnavailable()
        }
    }

    /** Appelle un modèle et renvoie le texte de sa réponse. */
    private suspend fun callModel(model: String, body: String, key: String): String {
        val request = Request.Builder()
            .url("$BASE_URL/$model:generateContent")
            .header("x-goog-api-key", key)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val call = client.newCall(request)
        call.timeout().timeout(PER_MODEL_TIMEOUT_S, TimeUnit.SECONDS)

        val (code, responseBody) = call.await()
        if (code !in 200..299) throw mapHttpError(code, responseBody, model)
        return withContext(Dispatchers.Default) { extractText(responseBody) }
    }

    /** Erreurs propres à un modèle donné : on tente le modèle suivant. */
    private fun isFallbackWorthy(e: Exception): Boolean = when (e) {
        is GeminiException.ModelNotFound,
        is GeminiException.ServerUnavailable,
        is GeminiException.QuotaExceeded -> true
        is InterruptedIOException -> true   // délai par modèle dépassé
        else -> false
    }

    // ------------------------------------------------------------------ Réponse

    /** Concatène le texte (hors "pensées") du premier candidat. */
    private fun extractText(responseBody: String): String {
        val root = try {
            JSONObject(responseBody)
        } catch (e: JSONException) {
            throw GeminiException.InvalidResponse("réponse non JSON", e)
        }

        root.optJSONObject("promptFeedback")?.optString("blockReason")
            ?.takeIf { it.isNotBlank() }
            ?.let { throw GeminiException.Blocked(it) }

        val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
            ?: throw GeminiException.InvalidResponse("aucun résultat")

        val finishReason = candidate.optString("finishReason")
        if (finishReason in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION")) {
            throw GeminiException.Blocked(finishReason)
        }

        val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
            ?: throw GeminiException.InvalidResponse("réponse vide ($finishReason)")

        val text = buildString {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                append(part.optString("text"))
            }
        }.trim()

        if (text.isEmpty()) throw GeminiException.InvalidResponse("texte vide ($finishReason)")
        return text
    }

    private fun mapHttpError(code: Int, body: String, modelName: String): GeminiException {
        val error = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
        val message = error?.optString("message").orEmpty()
        val status = error?.optString("status").orEmpty()
        val isKeyProblem = message.contains("API key", ignoreCase = true) ||
            body.contains("API_KEY_INVALID")

        return when {
            code == 400 && isKeyProblem -> GeminiException.InvalidApiKey()
            code == 401 || code == 403 -> GeminiException.InvalidApiKey(status.ifBlank { null })
            code == 404 -> GeminiException.ModelNotFound(modelName)
            code == 429 || status == "RESOURCE_EXHAUSTED" -> GeminiException.QuotaExceeded()
            code == 500 || code == 502 || code == 503 || code == 504 -> GeminiException.ServerUnavailable()
            else -> GeminiException.Http(code, message.take(160).ifBlank { null })
        }
    }

    /** Exécution OkHttp annulable par la coroutine (fermeture de la modale = requête annulée). */
    private suspend fun Call.await(): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use { it.code to (it.body?.string().orEmpty()) }
                }
                result.fold(
                    onSuccess = { cont.resume(it) },
                    onFailure = { if (!cont.isCancelled) cont.resumeWithException(it) }
                )
            }
        })
    }
}
