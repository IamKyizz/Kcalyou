package com.kyizz.kcalyou.ui

import android.content.Context

/** Saisie de repas non terminée. */
data class StoredDraft(
    val mode: AddMode,
    val text: String,
    val photoNote: String,
    val photoVoiceDurationMs: Long,
    val review: MealReview?,
    val reviewFromMode: AddMode,
    val createdAt: Long
) {
    /** Texte court affiché dans le bandeau "Reprendre". */
    fun preview(): String = when {
        review != null -> "Résultat non validé : ${review.nom} (${review.calories} kcal)"
        text.isNotBlank() -> "« ${text.trim().take(60)}${if (text.trim().length > 60) "…" else ""} »"
        mode == AddMode.PHOTO || photoNote.isNotBlank() -> "Photo de repas" + (photoNote.takeIf { it.isNotBlank() }?.let { " · « ${it.take(40)} »" } ?: "")
        else -> "Saisie en cours"
    }
}

/**
 * Sauvegarde légère du brouillon (texte, précisions, résultat non validé) dans les préférences :
 * il survit à la fermeture de l'app pendant [MAX_AGE_MS]. La photo, elle, n'est gardée qu'en
 * mémoire tant que l'app reste ouverte.
 */
class DraftStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("kcalyou_drafts", Context.MODE_PRIVATE)

    fun save(draft: StoredDraft) {
        prefs.edit()
            .putString(KEY_MODE, draft.mode.name)
            .putString(KEY_TEXT, draft.text)
            .putString(KEY_NOTE, draft.photoNote)
            .putLong(KEY_VOICE, draft.photoVoiceDurationMs)
            .putString(KEY_FROM, draft.reviewFromMode.name)
            .putLong(KEY_TIME, draft.createdAt)
            .putString(KEY_R_NOM, draft.review?.nom)
            .putString(KEY_R_KCAL, draft.review?.calories)
            .putString(KEY_R_P, draft.review?.proteines)
            .putString(KEY_R_G, draft.review?.glucides)
            .putString(KEY_R_L, draft.review?.lipides)
            .putString(KEY_R_PORTIONS, draft.review?.portions)
            .apply()
    }

    fun load(): StoredDraft? {
        val time = prefs.getLong(KEY_TIME, 0L)
        if (time == 0L || System.currentTimeMillis() - time > MAX_AGE_MS) {
            clear()
            return null
        }
        val mode = AddMode.entries.firstOrNull { it.name == prefs.getString(KEY_MODE, null) } ?: AddMode.CHOIX
        val from = AddMode.entries.firstOrNull { it.name == prefs.getString(KEY_FROM, null) } ?: AddMode.CHOIX
        val nom = prefs.getString(KEY_R_NOM, null)
        val review = if (nom != null) {
            MealReview(
                nom,
                prefs.getString(KEY_R_KCAL, "").orEmpty(),
                prefs.getString(KEY_R_P, "").orEmpty(),
                prefs.getString(KEY_R_G, "").orEmpty(),
                prefs.getString(KEY_R_L, "").orEmpty(),
                prefs.getString(KEY_R_PORTIONS, null)
            )
        } else {
            null
        }
        val text = prefs.getString(KEY_TEXT, "").orEmpty()
        val note = prefs.getString(KEY_NOTE, "").orEmpty()
        // Après un redémarrage, une photo (en mémoire) est perdue : sans texte ni résultat, rien à reprendre.
        if (text.isBlank() && note.isBlank() && review == null) {
            clear()
            return null
        }
        return StoredDraft(mode, text, note, 0L, review, from, time)
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val MAX_AGE_MS = 6 * 60 * 60 * 1000L
        const val KEY_MODE = "mode"
        const val KEY_TEXT = "text"
        const val KEY_NOTE = "note"
        const val KEY_VOICE = "voice"
        const val KEY_FROM = "from"
        const val KEY_TIME = "time"
        const val KEY_R_NOM = "r_nom"
        const val KEY_R_KCAL = "r_kcal"
        const val KEY_R_P = "r_p"
        const val KEY_R_G = "r_g"
        const val KEY_R_L = "r_l"
        const val KEY_R_PORTIONS = "r_portions"
    }
}
