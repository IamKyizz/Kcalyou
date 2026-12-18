@file:OptIn(ExperimentalForeignApi::class)

package com.kyizz.kcalyou.platform

import com.kyizz.kcalyou.data.audio.AudioRecordingException
import com.kyizz.kcalyou.util.nowMillis
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioRecorder
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionRecordPermissionGranted
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVLinearPCMBitDepthKey
import platform.AVFAudio.AVLinearPCMIsBigEndianKey
import platform.AVFAudio.AVLinearPCMIsFloatKey
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.AVFAudio.setActive
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import kotlin.math.pow

/**
 * Enregistrement vocal iOS (AVAudioRecorder) en WAV PCM 16 kHz mono : format accepté tel quel
 * par Gemini, environ 2 Mo pour la minute maximale.
 */
class IosAudioRecorder : AudioRecorder {

    override val mimeType: String = "audio/wav"

    private var recorder: AVAudioRecorder? = null
    private var path: String? = null
    private var startedAt = 0L
    private var maxJob: Job? = null
    private val scope = MainScope()

    override val isRecording: Boolean get() = recorder != null

    override val elapsedMs: Long get() = if (recorder != null) nowMillis() - startedAt else 0L

    override fun start(onMaxDurationReached: () -> Unit) {
        if (recorder != null) cancel()

        val session = AVAudioSession.sharedInstance()
        if (session.recordPermission != AVAudioSessionRecordPermissionGranted) {
            throw AudioRecordingException("L'accès au micro est nécessaire pour décrire ton repas à voix haute.")
        }
        session.setCategory(AVAudioSessionCategoryPlayAndRecord, withOptions = AVAudioSessionCategoryOptionDefaultToSpeaker, error = null)
        session.setActive(true, error = null)

        val dir = IosFiles.tempPath() + "/audio"
        IosFiles.delete(dir) // enregistrements orphelins d'une session précédente
        IosFiles.ensureDir(dir)
        val file = "$dir/repas_${nowMillis()}.wav"

        val settings = mapOf<Any?, Any?>(
            AVFormatIDKey to NSNumber(unsignedInt = kAudioFormatLinearPCM),
            AVSampleRateKey to NSNumber(double = 16_000.0),
            AVNumberOfChannelsKey to NSNumber(int = 1),
            AVLinearPCMBitDepthKey to NSNumber(int = 16),
            AVLinearPCMIsBigEndianKey to NSNumber(bool = false),
            AVLinearPCMIsFloatKey to NSNumber(bool = false)
        )
        val rec = AVAudioRecorder(uRL = NSURL.fileURLWithPath(file), settings = settings, error = null)
        rec.meteringEnabled = true
        if (!rec.prepareToRecord() || !rec.record()) {
            IosFiles.delete(file)
            throw AudioRecordingException(
                "Impossible de démarrer l'enregistrement : le micro est peut-être utilisé par une autre application."
            )
        }
        recorder = rec
        path = file
        startedAt = nowMillis()
        maxJob = scope.launch {
            delay(AudioRecorder.MAX_DURATION_MS.toLong())
            if (recorder === rec) onMaxDurationReached()
        }
    }

    override fun currentAmplitude(): Float {
        val r = recorder ?: return 0f
        r.updateMeters()
        // Décibels (−160 … 0) → niveau linéaire 0..1, adouci comme sur Android.
        val db = r.averagePowerForChannel(0u).toDouble().coerceIn(-60.0, 0.0)
        val linear = 10.0.pow(db / 20.0)
        return kotlin.math.sqrt(linear).toFloat().coerceIn(0f, 1f)
    }

    override fun stop(): RecordedAudio {
        val r = recorder ?: throw AudioRecordingException("Aucun enregistrement en cours.")
        val file = path ?: throw AudioRecordingException("Fichier audio introuvable.")
        val duration = nowMillis() - startedAt
        recorder = null
        path = null
        maxJob?.cancel()
        r.stop()
        AVAudioSession.sharedInstance().setActive(false, error = null)

        val size = (NSFileManager.defaultManager.attributesOfItemAtPath(file, error = null)
            ?.get("NSFileSize") as? NSNumber)?.longLongValue ?: 0L
        if (duration < AudioRecorder.MIN_DURATION_MS || !IosFiles.exists(file) || size <= 44L) {
            IosFiles.delete(file)
            throw AudioRecordingException("Enregistrement trop court. Maintiens l'enregistrement le temps de décrire ton repas.")
        }
        return RecordedAudio(file)
    }

    override fun cancel() {
        maxJob?.cancel()
        recorder?.let { r ->
            r.stop()
            r.deleteRecording()
        }
        recorder = null
        path?.let { IosFiles.delete(it) }
        path = null
    }
}
