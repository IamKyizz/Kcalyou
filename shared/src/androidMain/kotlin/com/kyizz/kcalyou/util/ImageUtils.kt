package com.kyizz.kcalyou.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Gestion des photos de repas : URI de capture caméra, décodage redimensionné (orientation EXIF
 * corrigée), compression JPEG pour Gemini et stockage local persistant.
 */
object ImageUtils {

    private const val PHOTO_DIR = "meal_photos"
    private const val CAPTURE_TEMP = "capture_tmp.jpg"

    /** Plus grand côté envoyé à Gemini : suffisant pour reconnaître un plat, léger à transférer. */
    const val MAX_DIMENSION = 1024
    const val JPEG_QUALITY = 85

    private fun authority(context: Context) = "${context.packageName}.fileprovider"

    private fun photoDir(context: Context): File =
        File(context.filesDir, PHOTO_DIR).apply { if (!exists()) mkdirs() }

    /** URI temporaire où l'appareil photo écrit la capture (ActivityResultContracts.TakePicture). */
    fun createCaptureUri(context: Context): Uri {
        val file = File(photoDir(context), CAPTURE_TEMP)
        if (file.exists()) file.delete()
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    /** Supprime le fichier pleine résolution de la dernière capture caméra. */
    fun clearCaptureTemp(context: Context) {
        File(photoDir(context), CAPTURE_TEMP).delete()
    }

    /**
     * Décode l'image pointée par [uri] (caméra ou galerie) en la réduisant à [maxDimension] px
     * sur son plus grand côté, orientation corrigée.
     */
    suspend fun loadScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION
    ): Bitmap = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(context, uri, maxDimension)
            } else {
                decodeLegacy(context, uri, maxDimension)
            }
        } catch (e: UserFacingException) {
            throw e
        } catch (e: Exception) {
            throw UserFacingException("Impossible de lire cette image. Essaie avec une autre photo.", e)
        }
    }

    private fun decodeWithImageDecoder(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        // ImageDecoder applique automatiquement l'orientation EXIF.
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val width = info.size.width
            val height = info.size.height
            val largest = max(width, height)
            if (largest > maxDimension) {
                val scale = maxDimension.toFloat() / largest
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1)
                )
            }
            // Bitmap logiciel : compressible en JPEG et dessinable partout.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun decodeLegacy(context: Context, uri: Uri, maxDimension: Int): Bitmap {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw UserFacingException("Impossible d'ouvrir cette image.")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw UserFacingException("Ce fichier n'est pas une image valide.")
        }

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDimension) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw UserFacingException("Impossible de décoder cette image.")

        val rotation = resolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        val largest = max(decoded.width, decoded.height)
        val scale = if (largest > maxDimension) maxDimension.toFloat() / largest else 1f
        if (scale == 1f && rotation == 0f) return decoded

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation)
        }
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed != decoded) decoded.recycle()
        return transformed
    }

    /** Compression JPEG envoyée à l'API Gemini. */
    suspend fun toJpegBytes(bitmap: Bitmap, quality: Int = JPEG_QUALITY): ByteArray =
        withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                    throw UserFacingException("Impossible de compresser la photo.")
                }
                out.toByteArray()
            }
        }

    /** Enregistre la photo (JPEG déjà compressé) dans le stockage privé et retourne son URI FileProvider. */
    suspend fun saveMealPhoto(context: Context, jpeg: ByteArray): Uri = withContext(Dispatchers.IO) {
        val file = File(photoDir(context), "meal_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out -> out.write(jpeg) }
        FileProvider.getUriForFile(context, authority(context), file)
    }

    /**
     * Retrouve l'URI MediaStore de l'original choisi dans la galerie, pour pouvoir proposer de le
     * mettre à la corbeille. Seules les photos locales sont prises en charge (pas les photos
     * cloud du sélecteur, qui n'existent pas dans la galerie du téléphone). Null si inconnu.
     */
    fun toMediaStoreUri(uri: Uri): Uri? {
        return try {
            when (uri.authority) {
                // Sélecteur de photos Android : content://media/picker/0/com.android.providers.media.photopicker/media/<id>
                "media" -> {
                    val segments = uri.pathSegments
                    when {
                        segments.firstOrNull()?.startsWith("picker") == true -> {
                            val isLocal = segments.any { it == "com.android.providers.media.photopicker" }
                            val id = uri.lastPathSegment?.toLongOrNull()
                            if (isLocal && id != null) {
                                android.content.ContentUris.withAppendedId(
                                    android.provider.MediaStore.Images.Media.getContentUri("external"), id
                                )
                            } else {
                                null
                            }
                        }
                        segments.contains("images") && uri.lastPathSegment?.toLongOrNull() != null -> uri
                        else -> null
                    }
                }
                // Repli (anciennes versions) : content://com.android.providers.media.documents/document/image:<id>
                "com.android.providers.media.documents" -> {
                    val docId = android.provider.DocumentsContract.getDocumentId(uri)
                    val parts = docId.split(":")
                    val id = parts.getOrNull(1)?.toLongOrNull()
                    if (parts.firstOrNull() == "image" && id != null) {
                        android.content.ContentUris.withAppendedId(
                            android.provider.MediaStore.Images.Media.getContentUri("external"), id
                        )
                    } else {
                        null
                    }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Supprime toutes les photos de repas (effacement des données). */
    suspend fun deleteAll(context: Context) {
        withContext(Dispatchers.IO) { File(context.filesDir, PHOTO_DIR).deleteRecursively() }
    }

    /** Supprime le fichier d'une photo de repas à partir de son URI stockée dans Room. */
    suspend fun deleteMealPhoto(context: Context, uriString: String) = withContext(Dispatchers.IO) {
        val name = Uri.parse(uriString).lastPathSegment ?: return@withContext
        val dir = photoDir(context)
        val file = File(dir, name)
        // Garde-fou : on ne supprime que dans le dossier des photos de repas.
        if (file.parentFile?.canonicalPath == dir.canonicalPath && file.exists()) {
            file.delete()
        }
    }
}
