package com.kyizz.kcalyou.data.ai

import android.content.Context
import com.kyizz.kcalyou.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Clé API Gemini de l'utilisateur, gardée dans les données privées de l'app : elle survit donc aux
 * mises à jour. Elle est exclue de la sauvegarde Google (voir res/xml/backup_rules.xml).
 *
 * [builtInKey] n'est renseignée que dans les builds debug (local.properties). Elle est recopiée au
 * premier lancement, pour qu'une mise à jour vers l'APK public, compilé sans clé, ne la perde pas.
 */
class ApiKeyStore(context: Context, builtInKey: String = BuildConfig.GEMINI_API_KEY) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _key = MutableStateFlow(prefs.getString(KEY, "").orEmpty())

    /** Clé en cours, vide s'il n'y en a pas. */
    val key: StateFlow<String> = _key.asStateFlow()

    init {
        // Une clé saisie dans l'app passe toujours avant celle du build.
        if (_key.value.isEmpty() && builtInKey.isNotBlank()) save(builtInKey)
    }

    fun save(raw: String) {
        val clean = clean(raw)
        prefs.edit().putString(KEY, clean).apply()
        _key.value = clean
    }

    fun clear() {
        prefs.edit().clear().apply()
        _key.value = ""
    }

    companion object {
        const val PREFS_NAME = "kcalyou_api_key"
        private const val KEY = "gemini"
        private const val MIN_LENGTH = 20

        /**
         * Retire ce qui s'ajoute souvent au copier-coller : espaces, retours à la ligne, guillemets,
         * "GEMINI_API_KEY=". Seuls les caractères acceptés dans un en-tête HTTP sont gardés.
         */
        fun clean(raw: String): String = raw.trim()
            .removePrefix("GEMINI_API_KEY=")
            .filter { it in '!'..'~' && it != '"' && it != '\'' && it != '`' }

        /** Longueur seulement : le format des clés Google change (AIza…, puis AQ.…). */
        fun looksComplete(raw: String): Boolean = clean(raw).length >= MIN_LENGTH

        /** Fin de clé affichable sans la révéler. */
        fun masked(key: String): String = if (key.length < MIN_LENGTH) "—" else "•••• " + key.takeLast(4)
    }
}

/** Résultat du test d'une clé auprès de Google. */
enum class ApiKeyCheck { VALID, REFUSED, UNVERIFIED }
