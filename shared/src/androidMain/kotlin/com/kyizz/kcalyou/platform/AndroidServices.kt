package com.kyizz.kcalyou.platform

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.asImageBitmap
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import com.kyizz.kcalyou.data.audio.AudioRecorderHelper
import com.kyizz.kcalyou.data.local.KcalDatabase
import com.kyizz.kcalyou.util.ImageUtils

/** Services Android ; les rappels (AlarmManager, notifications) sont fournis par l'app. */
fun createAndroidServices(context: Context, reminders: MealReminders): AppServices {
    val app = context.applicationContext
    return AppServices(
        dao = KcalDatabase.get(app).appDao(),
        gemini = GeminiNutritionService(),
        photos = AndroidPhotoStore(app),
        recorder = AndroidAudioRecorder(app),
        reminders = reminders,
        prefs = SharedPreferencesStore(app, "kcalyou_drafts")
    )
}

/** Photos : décodage via ContentResolver, stockage privé partagé par FileProvider. */
class AndroidPhotoStore(private val context: Context) : PhotoStore {

    override suspend fun load(uri: String): MealPhoto {
        val bitmap: Bitmap = ImageUtils.loadScaledBitmap(context, Uri.parse(uri))
        return MealPhoto(ImageUtils.toJpegBytes(bitmap), bitmap.asImageBitmap())
    }

    override suspend fun save(photo: MealPhoto): String =
        ImageUtils.saveMealPhoto(context, photo.jpeg).toString()

    override suspend fun delete(uri: String) = ImageUtils.deleteMealPhoto(context, uri)

    override suspend fun deleteAll() = ImageUtils.deleteAll(context)

    override fun clearCaptureTemp() = ImageUtils.clearCaptureTemp(context)

    /** La corbeille de la galerie (MediaStore.createTrashRequest) demande Android 11. */
    override fun galleryOriginalUri(pickedUri: String): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ImageUtils.toMediaStoreUri(Uri.parse(pickedUri))?.toString()
        } else {
            null
        }
}

/** Enregistrement vocal MediaRecorder (M4A / AAC). */
class AndroidAudioRecorder(context: Context) : AudioRecorder {
    private val helper = AudioRecorderHelper(context)

    override val mimeType: String = AudioRecorderHelper.MIME_TYPE
    override val isRecording: Boolean get() = helper.isRecording
    override val elapsedMs: Long get() = helper.elapsedMs

    override fun start(onMaxDurationReached: () -> Unit) {
        helper.start(onMaxDurationReached)
    }

    override fun currentAmplitude(): Float = helper.currentAmplitude()

    override fun stop(): RecordedAudio = RecordedAudio(helper.stop().absolutePath)

    override fun cancel() = helper.cancel()
}

/** Préférences Android (SharedPreferences). */
class SharedPreferencesStore(context: Context, name: String) : KeyValueStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun getLong(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0L) else null

    override fun edit(block: KeyValueStore.Editor.() -> Unit) {
        val editor = prefs.edit()
        object : KeyValueStore.Editor {
            override fun putString(key: String, value: String?) {
                editor.putString(key, value)
            }

            override fun putLong(key: String, value: Long) {
                editor.putLong(key, value)
            }

            override fun clear() {
                editor.clear()
            }
        }.block()
        editor.apply()
    }
}
