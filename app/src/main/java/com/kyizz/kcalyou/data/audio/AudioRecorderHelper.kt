package com.kyizz.kcalyou.data.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.kyizz.kcalyou.util.UserFacingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt

class AudioRecordingException(message: String, cause: Throwable? = null) :
    UserFacingException(message, cause)

/**
 * Enregistrement vocal réel via MediaRecorder : conteneur MPEG-4 (.m4a), encodage AAC mono.
 * Le fichier est écrit dans cacheDir/audio puis lu en octets pour être envoyé à Gemini.
 */
class AudioRecorderHelper(context: Context) {

    companion object {
        /** Type MIME transmis à Gemini pour un fichier M4A (AAC dans un conteneur MP4). */
        const val MIME_TYPE = "audio/mp4"
        const val MAX_DURATION_MS = 60_000
        private const val MIN_DURATION_MS = 800L
        private const val SAMPLING_RATE = 16_000   // la voix n'a pas besoin de plus
        private const val BIT_RATE = 48_000
    }

    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAt = 0L

    val isRecording: Boolean get() = recorder != null

    /** Durée écoulée depuis le début de l'enregistrement en cours (ms). */
    val elapsedMs: Long
        get() = if (recorder != null) SystemClock.elapsedRealtime() - startedAt else 0L

    /**
     * Démarre l'enregistrement. [onMaxDurationReached] est appelé (thread principal) quand la
     * durée maximale de [MAX_DURATION_MS] est atteinte.
     */
    fun start(onMaxDurationReached: () -> Unit): File {
        if (recorder != null) cancel()

        val granted = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            throw AudioRecordingException("L'accès au micro est nécessaire pour décrire ton repas à voix haute.")
        }

        val dir = File(appContext.cacheDir, "audio").apply { if (!exists()) mkdirs() }
        // Nettoyage des enregistrements orphelins d'une session précédente.
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "repas_${System.currentTimeMillis()}.m4a")

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(SAMPLING_RATE)
                setAudioEncodingBitRate(BIT_RATE)
                setMaxDuration(MAX_DURATION_MS)
                setOutputFile(file.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        onMaxDurationReached()
                    }
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            runCatching { mediaRecorder.release() }
            file.delete()
            throw AudioRecordingException(
                "Impossible de démarrer l'enregistrement : le micro est peut-être utilisé par une autre application.",
                e
            )
        }

        recorder = mediaRecorder
        outputFile = file
        startedAt = SystemClock.elapsedRealtime()
        return file
    }

    /** Niveau sonore normalisé 0..1 depuis le dernier appel (pour l'indicateur visuel). */
    fun currentAmplitude(): Float {
        val r = recorder ?: return 0f
        val raw = runCatching { r.maxAmplitude }.getOrDefault(0)
        return sqrt((raw / 32767f).coerceIn(0f, 1f))
    }

    /** Arrête l'enregistrement et retourne le fichier M4A finalisé. */
    fun stop(): File {
        val r = recorder ?: throw AudioRecordingException("Aucun enregistrement en cours.")
        val file = outputFile ?: throw AudioRecordingException("Fichier audio introuvable.")
        val duration = SystemClock.elapsedRealtime() - startedAt
        recorder = null
        outputFile = null

        var stoppedCleanly = true
        try {
            r.stop()
        } catch (e: RuntimeException) {
            // stop() lève une exception si aucune donnée n'a été capturée, ou si l'arrêt
            // automatique (durée max) a déjà eu lieu : dans ce dernier cas le fichier est valide.
            stoppedCleanly = duration >= MAX_DURATION_MS - 1_000
        } finally {
            runCatching { r.release() }
        }

        if (!stoppedCleanly || duration < MIN_DURATION_MS || !file.exists() || file.length() == 0L) {
            file.delete()
            throw AudioRecordingException("Enregistrement trop court. Maintiens l'enregistrement le temps de décrire ton repas.")
        }
        return file
    }

    /** Annule l'enregistrement en cours et supprime le fichier. */
    fun cancel() {
        recorder?.let { r ->
            runCatching { r.stop() }
            runCatching { r.release() }
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    /** Lit les octets du fichier audio (thread IO). */
    suspend fun readBytes(file: File): ByteArray = withContext(Dispatchers.IO) { file.readBytes() }
}
