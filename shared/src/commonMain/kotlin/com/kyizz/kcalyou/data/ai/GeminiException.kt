package com.kyizz.kcalyou.data.ai

import com.kyizz.kcalyou.util.UserFacingException

/**
 * Erreurs de l'analyse IA, chacune avec un message clair affichable directement.
 */
sealed class GeminiException(message: String, cause: Throwable? = null) :
    UserFacingException(message, cause) {

    class MissingApiKey : GeminiException(
        "Clé API Gemini manquante. Ajoute GEMINI_API_KEY dans local.properties puis recompile l'application."
    )

    class InvalidApiKey(detail: String? = null) : GeminiException(
        "Clé API Gemini refusée" + (detail?.let { " ($it)" } ?: "") +
            ". Vérifie la clé dans local.properties."
    )

    class QuotaExceeded : GeminiException(
        "Quota gratuit de l'API atteint pour le moment. Réessaie dans une minute (ou demain si la limite journalière est atteinte)."
    )

    class ServerUnavailable : GeminiException(
        "Le service Gemini est surchargé. Réessaie dans quelques secondes."
    )

    class ModelNotFound(model: String) : GeminiException(
        "Le modèle \"$model\" n'est plus disponible. Mets à jour GeminiNutritionService.MODEL_CANDIDATES."
    )

    class Blocked(reason: String) : GeminiException(
        "L'analyse a été bloquée par le filtre de sécurité ($reason). Essaie une autre formulation ou une autre photo."
    )

    class NotFood : GeminiException(
        "Aucun aliment reconnu. Essaie une photo plus nette ou décris ton repas plus précisément."
    )

    class NotActivity : GeminiException(
        "Activité non reconnue. Précise le type d'effort (ex. : « 45 min de vélo en ville »)."
    )

    class InvalidResponse(detail: String, cause: Throwable? = null) : GeminiException(
        "Réponse de l'IA inexploitable ($detail). Réessaie.", cause
    )

    class Http(code: Int, detail: String?) : GeminiException(
        "Erreur du service d'analyse (HTTP $code)" + (detail?.let { " : $it" } ?: "") + "."
    )
}
