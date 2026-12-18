package com.kyizz.kcalyou.data.ai

import com.kyizz.kcalyou.AppConfig
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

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
    private val apiKey: String = AppConfig.GEMINI_API_KEY,
    private val models: List<String> = MODEL_CANDIDATES,
    private val client: HttpClient = defaultClient()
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

        /** Délai maximal par modèle avant de basculer sur le suivant. */
        private const val PER_MODEL_TIMEOUT_S = 45L

        val SYSTEM_INSTRUCTION = """
            Tu es un nutritionniste expert chargé d'estimer la valeur nutritionnelle d'un repas
            à partir d'une photo, d'une description écrite ou d'un message vocal en français.

            RÈGLES STRICTES DE RÉPONSE :
            1. Réponds UNIQUEMENT avec un objet JSON pur, sans balises markdown, sans ```json,
               sans texte avant ou après.
            2. Le JSON contient EXACTEMENT ces 5 champs :
               {"nom": String, "calories": Int, "proteines": Int, "lipides": Int, "glucides": Int}
            3. "nom" : nom court et appétissant du repas en français (3 à 6 mots maximum),
               par exemple "Omelette et pain complet".
            4. "calories" en kcal, "proteines", "lipides" et "glucides" en grammes :
               des nombres ENTIERS, positifs, pour la totalité du repas décrit ou visible.
            5. Estime les portions de façon réaliste (taille d'assiette standard, quantités
               indiquées par l'utilisateur en priorité). Utilise les valeurs nutritionnelles
               de référence (table CIQUAL / USDA). Les calories doivent rester cohérentes avec
               les macros : protéines × 4 + glucides × 4 + lipides × 9 ≈ calories.
            6. Si plusieurs aliments sont présents, additionne-les en un seul repas.
            7. Si aucun aliment ni boisson n'est identifiable, réponds exactement :
               {"nom": "INCONNU", "calories": 0, "proteines": 0, "lipides": 0, "glucides": 0}
        """.trimIndent()

        val ACTIVITY_SYSTEM_INSTRUCTION = """
            Tu es un physiologiste du sport. Tu estimes la dépense énergétique d'une activité physique.

            RÈGLES STRICTES DE RÉPONSE :
            1. Réponds UNIQUEMENT avec un objet JSON pur, sans markdown ni texte autour.
            2. Le JSON contient EXACTEMENT : {"nom": String, "calories": Int}
            3. "nom" : nom court de l'activité en français (2 à 5 mots), par exemple "Footing modéré".
            4. "calories" : kcal TOTALES dépensées pendant l'activité (entier positif), calculées avec
               les METs du Compendium of Physical Activities, ajustés selon l'intensité, la description,
               le poids et la composition corporelle (plus de masse maigre = dépense un peu plus élevée).
            5. Reste réaliste et plutôt prudent : ne surestime pas.
            6. Si l'activité décrite n'est pas une activité physique, réponds :
               {"nom": "INCONNU", "calories": 0}
        """.trimIndent()

        /** Client HTTP multiplateforme (OkHttp sur Android, NSURLSession sur iOS). */
        fun defaultClient(): HttpClient = HttpClient {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 20_000
                socketTimeoutMillis = 90_000
                requestTimeoutMillis = 120_000
            }
        }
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

    // ------------------------------------------------------------------ Requête

    private fun textPart(text: String): JsonObject = buildJsonObject { put("text", text) }

    @OptIn(ExperimentalEncodingApi::class)
    private fun inlineDataPart(mimeType: String, bytes: ByteArray): JsonObject = buildJsonObject {
        putJsonObject("inlineData") {
            put("mimeType", mimeType)
            put("data", Base64.Default.encode(bytes))
        }
    }

    /** Schéma JSON d'objet à champs typés (STRING / INTEGER), tous obligatoires. */
    private fun objectSchema(vararg fields: Pair<String, String>): JsonObject {
        val names = buildJsonArray { fields.forEach { add(JsonPrimitive(it.first)) } }
        return buildJsonObject {
            put("type", "OBJECT")
            putJsonObject("properties") {
                fields.forEach { (name, type) -> putJsonObject(name) { put("type", type) } }
            }
            put("required", names)
            put("propertyOrdering", names)
        }
    }

    private val mealSchema: JsonObject
        get() = objectSchema(
            "nom" to "STRING", "calories" to "INTEGER", "proteines" to "INTEGER",
            "lipides" to "INTEGER", "glucides" to "INTEGER"
        )

    private fun buildRequestBody(parts: List<JsonObject>, systemInstruction: String, schema: JsonObject): String {
        return buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { add(textPart(systemInstruction)) }
            }
            putJsonArray("contents") {
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("parts", JsonArray(parts))
                    }
                )
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
                put("responseSchema", schema)
            }
        }.toString()
    }

    /** Dernier modèle ayant répondu : essayé en premier lors des analyses suivantes. */
    @Volatile
    private var preferredModel: String? = null

    private suspend fun generate(parts: List<JsonObject>): NutritionResult =
        generate(parts, SYSTEM_INSTRUCTION, mealSchema, NutritionResult::parse)

    private suspend fun <T> generate(
        parts: List<JsonObject>,
        systemInstruction: String,
        schema: JsonObject,
        parse: (String) -> T
    ): T {
        if (apiKey.isBlank()) throw GeminiException.MissingApiKey()
        if (models.isEmpty()) throw GeminiException.ModelNotFound("aucun modèle configuré")

        val body = withContext(Dispatchers.Default) { buildRequestBody(parts, systemInstruction, schema) }
        val ordered = preferredModel
            ?.takeIf { it in models }
            ?.let { listOf(it) + (models - it) }
            ?: models

        var lastError: Exception? = null
        for ((index, model) in ordered.withIndex()) {
            try {
                val text = callModel(model, body)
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
            is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException ->
                GeminiException.ServerUnavailable()
            is Exception -> e
            else -> GeminiException.ServerUnavailable()
        }
    }

    /** Appelle un modèle et renvoie le texte de sa réponse (requête annulée avec la coroutine). */
    private suspend fun callModel(model: String, body: String): String {
        val response = client.post("$BASE_URL/$model:generateContent") {
            header("x-goog-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(body)
            timeout { requestTimeoutMillis = PER_MODEL_TIMEOUT_S * 1000 }
        }
        val code = response.status.value
        val responseBody = response.bodyAsText()
        if (code !in 200..299) throw mapHttpError(code, responseBody, model)
        return withContext(Dispatchers.Default) { extractText(responseBody) }
    }

    /** Erreurs propres à un modèle donné : on tente le modèle suivant. */
    private fun isFallbackWorthy(e: Exception): Boolean = when (e) {
        is GeminiException.ModelNotFound,
        is GeminiException.ServerUnavailable,
        is GeminiException.QuotaExceeded -> true
        // Délai par modèle dépassé
        is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException -> true
        else -> false
    }

    // ------------------------------------------------------------------ Réponse

    /** Concatène le texte (hors "pensées") du premier candidat. */
    private fun extractText(responseBody: String): String {
        val root = try {
            Json.parseToJsonElement(responseBody) as? JsonObject
        } catch (e: Exception) {
            throw GeminiException.InvalidResponse("réponse non JSON", e)
        } ?: throw GeminiException.InvalidResponse("réponse non JSON")

        root.obj("promptFeedback")?.string("blockReason")
            ?.takeIf { it.isNotBlank() }
            ?.let { throw GeminiException.Blocked(it) }

        val candidate = (root["candidates"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: throw GeminiException.InvalidResponse("aucun résultat")

        val finishReason = candidate.string("finishReason")
        if (finishReason in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION")) {
            throw GeminiException.Blocked(finishReason)
        }

        val parts = candidate.obj("content")?.get("parts") as? JsonArray
            ?: throw GeminiException.InvalidResponse("réponse vide ($finishReason)")

        val text = buildString {
            for (element in parts) {
                val part = element as? JsonObject ?: continue
                if ((part["thought"] as? JsonPrimitive)?.booleanOrNull == true) continue
                append(part.string("text"))
            }
        }.trim()

        if (text.isEmpty()) throw GeminiException.InvalidResponse("texte vide ($finishReason)")
        return text
    }

    private fun mapHttpError(code: Int, body: String, modelName: String): GeminiException {
        val error = runCatching { (Json.parseToJsonElement(body) as? JsonObject)?.obj("error") }.getOrNull()
        val message = error?.string("message").orEmpty()
        val status = error?.string("status").orEmpty()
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
}
