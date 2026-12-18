@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.kyizz.kcalyou.platform

import androidx.compose.ui.graphics.toComposeImageBitmap
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import com.kyizz.kcalyou.data.local.IosDatabase
import com.kyizz.kcalyou.util.UserFacingException
import com.kyizz.kcalyou.util.nowMillis
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.posix.memcpy
import kotlin.math.max
import kotlin.math.roundToInt

/** Tous les services iOS. */
fun createIosServices(): AppServices = AppServices(
    dao = IosDatabase.instance.appDao(),
    gemini = GeminiNutritionService(),
    photos = IosPhotoStore(),
    recorder = IosAudioRecorder(),
    reminders = IosMealReminders(),
    prefs = UserDefaultsStore()
)

/** Dossiers de l'app. */
object IosFiles {
    fun documentsPath(): String {
        @Suppress("UNCHECKED_CAST")
        val paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true) as List<String>
        return paths.first()
    }

    fun tempPath(): String = NSTemporaryDirectory().trimEnd('/')

    fun ensureDir(path: String) {
        NSFileManager.defaultManager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
    }

    fun delete(path: String) {
        NSFileManager.defaultManager.removeItemAtPath(path, error = null)
    }

    fun exists(path: String): Boolean = NSFileManager.defaultManager.fileExistsAtPath(path)
}

internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val bytes = ByteArray(size)
    if (size > 0) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}

internal fun ByteArray.toNSData(): NSData = usePinned {
    NSData.create(bytes = it.addressOf(0), length = size.toULong())
}

/**
 * Photos de repas : les photos enregistrées sont stockées sous Documents/meal_photos et
 * référencées par un chemin RELATIF ("meal_photos/xxx.jpg") : le dossier de l'app change de
 * chemin absolu à chaque mise à jour sur iOS.
 */
class IosPhotoStore : PhotoStore {

    private val photoDir get() = IosFiles.documentsPath() + "/" + PHOTO_DIR

    override suspend fun load(uri: String): MealPhoto = withContext(Dispatchers.IO) {
        val path = absolutePath(uri)
        val data = NSData.dataWithContentsOfFile(path)
            ?: throw UserFacingException("Impossible d'ouvrir cette image.")
        val image = UIImage.imageWithData(data)
            ?: throw UserFacingException("Ce fichier n'est pas une image valide.")
        val scaled = scale(image, MAX_DIMENSION)
        val jpegData = UIImageJPEGRepresentation(scaled, JPEG_QUALITY)
            ?: throw UserFacingException("Impossible de compresser la photo.")
        val jpeg = jpegData.toByteArray()
        MealPhoto(jpeg, Image.makeFromEncoded(jpeg).toComposeImageBitmap())
    }

    override suspend fun save(photo: MealPhoto): String = withContext(Dispatchers.IO) {
        IosFiles.ensureDir(photoDir)
        val name = "meal_${nowMillis()}.jpg"
        if (!photo.jpeg.toNSData().writeToFile(photoDir + "/" + name, atomically = true)) {
            throw UserFacingException("Impossible d'enregistrer la photo.")
        }
        "$PHOTO_DIR/$name"
    }

    override suspend fun delete(uri: String) {
        withContext(Dispatchers.IO) {
            // Garde-fou : on ne supprime que dans le dossier des photos de repas.
            if (uri.startsWith("$PHOTO_DIR/") && !uri.contains("..")) IosFiles.delete(absolutePath(uri))
        }
    }

    override suspend fun deleteAll() {
        withContext(Dispatchers.IO) { IosFiles.delete(photoDir) }
    }

    override fun clearCaptureTemp() {
        IosFiles.delete(captureTempPath())
    }

    override fun galleryOriginalUri(pickedUri: String): String? = null

    companion object {
        const val PHOTO_DIR = "meal_photos"
        const val MAX_DIMENSION = 1024.0
        const val JPEG_QUALITY = 0.85

        /** Fichier temporaire où l'appareil photo / la galerie déposent l'image choisie. */
        fun captureTempPath(): String = IosFiles.tempPath() + "/capture_tmp.jpg"

        /** Chemin absolu d'une photo (relative = enregistrée dans Documents). */
        fun absolutePath(uri: String): String = when {
            uri.startsWith("file://") -> uri.removePrefix("file://")
            uri.startsWith("/") -> uri
            else -> IosFiles.documentsPath() + "/" + uri
        }

        /** Réduit l'image (plus grand côté ≤ [maxDimension] points) ; l'orientation est appliquée au dessin. */
        fun scale(image: UIImage, maxDimension: Double): UIImage {
            val (width, height) = image.size.useContents { width to height }
            val largest = max(width, height)
            val factor = if (largest > maxDimension) maxDimension / largest else 1.0
            val w = (width * factor).roundToInt().coerceAtLeast(1).toDouble()
            val h = (height * factor).roundToInt().coerceAtLeast(1).toDouble()
            val format = UIGraphicsImageRendererFormat.defaultFormat().apply { scale = 1.0 }
            val renderer = UIGraphicsImageRenderer(size = CGSizeMake(w, h), format = format)
            return renderer.imageWithActions { _ -> image.drawInRect(CGRectMake(0.0, 0.0, w, h)) }
        }
    }
}

/** Préférences iOS (NSUserDefaults), préfixées pour ne pas se mélanger. */
class UserDefaultsStore(private val prefix: String = "kcalyou_drafts.") : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun getString(key: String): String? = defaults.stringForKey(prefix + key)

    override fun getLong(key: String): Long? =
        if (defaults.objectForKey(prefix + key) != null) defaults.integerForKey(prefix + key) else null

    override fun edit(block: KeyValueStore.Editor.() -> Unit) {
        object : KeyValueStore.Editor {
            override fun putString(key: String, value: String?) {
                if (value == null) defaults.removeObjectForKey(prefix + key) else defaults.setObject(value, prefix + key)
            }

            override fun putLong(key: String, value: Long) {
                defaults.setInteger(value, prefix + key)
            }

            override fun clear() {
                defaults.dictionaryRepresentation().keys
                    .filterIsInstance<String>()
                    .filter { it.startsWith(prefix) }
                    .forEach { defaults.removeObjectForKey(it) }
            }
        }.block()
    }
}
