package com.kyizz.kcalyou.data.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/* Lecture tolérante d'objets JSON (équivalents de optJSONObject / optString d'org.json). */

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

/** Texte du champ, "" s'il est absent ou nul (les nombres sont rendus en texte). */
internal fun JsonObject.string(key: String): String {
    val value = this[key] as? JsonPrimitive ?: return ""
    return if (value is JsonNull) "" else value.content
}

/** Parse un objet JSON, ou lève [GeminiException.InvalidResponse]. */
internal fun parseJsonObject(text: String): JsonObject = try {
    Json.parseToJsonElement(text) as? JsonObject
} catch (e: Exception) {
    throw GeminiException.InvalidResponse("JSON illisible", e)
} ?: throw GeminiException.InvalidResponse("JSON illisible")

/**
 * Nombre tolérant : 12, 12.6, "12", "12,5 g". Null si absent ou illisible.
 * [commaAsDecimal] : "12,5" est lu 12.5.
 */
internal fun JsonObject.lenientNumber(key: String, commaAsDecimal: Boolean = true): Double? {
    val value = this[key] as? JsonPrimitive ?: return null
    if (value is JsonNull) return null
    return if (value.isString) {
        val text = if (commaAsDecimal) value.content.replace(',', '.') else value.content
        text.filter { it.isDigit() || it == '.' }.toDoubleOrNull()
    } else {
        value.content.toDoubleOrNull()
    }
}
