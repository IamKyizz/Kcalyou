package com.kyizz.kcalyou.platform

import androidx.compose.ui.graphics.ImageBitmap
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import com.kyizz.kcalyou.data.local.AppDao
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ReminderEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/*
 * Ce que chaque plateforme (Android, iOS) fournit au code commun. Le ViewModel et les écrans
 * ne parlent qu'à ces interfaces : aucune API Android ou iOS dans le code partagé.
 */

/** Dépendances de l'application (injection manuelle, sans framework). */
class AppServices(
    val dao: AppDao,
    val gemini: GeminiNutritionService,
    val photos: PhotoStore,
    val recorder: AudioRecorder,
    val reminders: MealReminders,
    val prefs: KeyValueStore
)

/** Photo de repas prête : JPEG réduit à 1024 px (envoyé à Gemini, enregistré) + image affichable. */
class MealPhoto(val jpeg: ByteArray, val image: ImageBitmap)

/** Photos de repas : décodage (caméra / galerie), stockage privé de l'app, suppression. */
interface PhotoStore {
    /** Décode la photo pointée par [uri] (réduite, orientation corrigée). Lève UserFacingException. */
    suspend fun load(uri: String): MealPhoto

    /** Enregistre la photo dans le stockage privé de l'app et renvoie son URI. */
    suspend fun save(photo: MealPhoto): String

    /** Supprime une photo enregistrée par [save]. */
    suspend fun delete(uri: String)

    /** Supprime toutes les photos de repas (effacement des données). */
    suspend fun deleteAll()

    /** Supprime le fichier pleine résolution de la dernière capture caméra. */
    fun clearCaptureTemp()

    /**
     * URI de l'original dans la galerie, pour proposer de le mettre à la corbeille le lendemain.
     * Null si ce n'est pas possible (photo cloud, iOS…).
     */
    fun galleryOriginalUri(pickedUri: String): String?
}

/** Enregistrement vocal (micro). */
interface AudioRecorder {
    /** Type MIME du fichier produit, transmis à Gemini. */
    val mimeType: String
    val isRecording: Boolean

    /** Durée écoulée depuis le début de l'enregistrement en cours (ms). */
    val elapsedMs: Long

    /** Démarre l'enregistrement ; [onMaxDurationReached] est appelé sur le thread principal. */
    fun start(onMaxDurationReached: () -> Unit)

    /** Niveau sonore normalisé 0..1 (indicateur visuel). */
    fun currentAmplitude(): Float

    /** Arrête l'enregistrement et renvoie le fichier finalisé. Lève UserFacingException s'il est trop court. */
    fun stop(): RecordedAudio

    /** Annule l'enregistrement en cours et supprime le fichier. */
    fun cancel()

    companion object {
        const val MAX_DURATION_MS = 60_000
        const val MIN_DURATION_MS = 800L
    }
}

/** Fichier audio enregistré. */
class RecordedAudio(val path: String) {
    fun exists(): Boolean = SystemFileSystem.exists(Path(path))

    fun delete() {
        runCatching { SystemFileSystem.delete(Path(path), mustExist = false) }
    }

    suspend fun readBytes(): ByteArray = withContext(Dispatchers.IO) {
        SystemFileSystem.source(Path(path)).buffered().use { it.readByteArray() }
    }
}

/** Rappels de repas (notifications planifiées). */
interface MealReminders {
    /** Les notifications sont autorisées pour l'app. */
    suspend fun canNotify(): Boolean

    /** Affiche tout de suite un rappel d'exemple. */
    fun showTest(type: MealType)

    fun schedule(reminder: ReminderEntity)
    fun cancel(type: MealType)
    fun cancelAll()

    /** Applique l'état complet des rappels : planifie les actifs, annule les autres. */
    fun applyAll(reminders: List<ReminderEntity>) {
        reminders.forEach { reminder ->
            if (reminder.enabled && reminder.weekTimes().any { it != null }) schedule(reminder) else cancel(reminder.mealType)
        }
    }
}

/** Petites préférences persistantes (brouillon de saisie). */
interface KeyValueStore {
    fun getString(key: String): String?
    fun getLong(key: String): Long?
    fun edit(block: Editor.() -> Unit)

    interface Editor {
        fun putString(key: String, value: String?)
        fun putLong(key: String, value: Long)
        fun clear()
    }
}
