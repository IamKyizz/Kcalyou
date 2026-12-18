@file:OptIn(ExperimentalForeignApi::class)

package com.kyizz.kcalyou.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import com.kyizz.kcalyou.ui.MainViewModel
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionRecordPermissionDenied
import platform.AVFAudio.AVAudioSessionRecordPermissionGranted
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.writeToFile
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.math.sqrt

actual object PlatformInfo {
    actual val dynamicColorAvailable: Boolean = false
    actual val dynamicColorSubtitle: String = "Réservé à Android 12 et plus."
    actual val galleryCleanupSubtitle: String =
        "Le lendemain, la copie de la photo dans l'app est effacée (l'original reste dans ta photothèque)."
    actual val notificationPermissionInApp: Boolean = true
}

private fun onMain(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)

/** Contrôleur affiché au premier plan (pour présenter l'appareil photo / la galerie). */
private fun topViewController(): UIViewController? {
    var top = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

private fun openSettings() {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
    UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any?>(), completionHandler = null)
}

/** Reçoit l'image choisie (appareil photo ou photothèque). */
private class ImagePickerDelegate(
    private val onImage: (UIImage) -> Unit
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {

    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, completion = null)
        if (image != null) onImage(image)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
    }
}

@Composable
actual fun rememberMediaActions(viewModel: MainViewModel): MediaActions {
    val vm by rememberUpdatedState(viewModel)
    // Le délégué doit rester en mémoire tant que le sélecteur est ouvert.
    val holder = remember { mutableStateOf<ImagePickerDelegate?>(null) }

    fun present(source: UIImagePickerControllerSourceType, fromGallery: Boolean) {
        if (!UIImagePickerController.isSourceTypeAvailable(source)) {
            vm.onPermissionDenied(
                if (fromGallery) "La photothèque n'est pas disponible." else "Aucun appareil photo n'est disponible. Choisis une photo dans la galerie."
            )
            return
        }
        val delegate = ImagePickerDelegate { image ->
            // L'image originale est déposée dans un fichier temporaire, puis réduite par le PhotoStore.
            val path = IosPhotoStore.captureTempPath()
            val data = UIImageJPEGRepresentation(image, 0.95)
            if (data != null && data.writeToFile(path, atomically = true)) {
                vm.onPhotoSelected(path, fromGallery = fromGallery)
            } else {
                vm.onPermissionDenied("Impossible de lire cette image. Essaie avec une autre photo.")
            }
            holder.value = null
        }
        holder.value = delegate
        val picker = UIImagePickerController().apply {
            sourceType = source
            this.delegate = delegate
        }
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }

    fun takePhoto() {
        val camera = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> present(camera, fromGallery = false)
            AVAuthorizationStatusNotDetermined -> AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                onMain {
                    if (granted) present(camera, fromGallery = false)
                    else vm.onPermissionDenied("L'accès à l'appareil photo est nécessaire pour analyser une photo. Autorise-le dans les réglages.")
                }
            }
            else -> vm.onPermissionDenied("L'accès à l'appareil photo est nécessaire pour analyser une photo. Autorise-le dans les réglages.")
        }
    }

    fun startRecording() {
        val session = AVAudioSession.sharedInstance()
        when (session.recordPermission) {
            AVAudioSessionRecordPermissionGranted -> vm.startRecording()
            AVAudioSessionRecordPermissionDenied ->
                vm.onPermissionDenied("L'accès au micro est nécessaire pour l'ajout vocal. Autorise-le dans les réglages.")
            else -> session.requestRecordPermission { granted ->
                onMain {
                    if (granted) vm.startRecording()
                    else vm.onPermissionDenied("L'accès au micro est nécessaire pour l'ajout vocal. Autorise-le dans les réglages.")
                }
            }
        }
    }

    return remember {
        MediaActions(
            takePhoto = { takePhoto() },
            pickFromGallery = {
                present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary, fromGallery = true)
            },
            startRecording = { startRecording() },
            openAppSettings = { openSettings() },
            // Pas de corbeille de photothèque sur iOS : la demande est simplement close.
            trashGalleryPhotos = { items -> vm.onGalleryCleanupHandled(items, trashed = false) }
        )
    }
}

@Composable
actual fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val currentOnResult by rememberUpdatedState(onResult)
    return remember {
        {
            UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
                UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
            ) { granted, _ -> onMain { currentOnResult(granted) } }
        }
    }
}

@Composable
actual fun rememberNotificationSettingsOpener(): () -> Unit = remember { { openSettings() } }

@Composable
actual fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme? = null

/** Accéléromètre (Core Motion) : secouer l'iPhone fait gigoter les pupilles de Pierrot. */
@Composable
actual fun rememberGravityTarget(): State<Offset?> {
    val target: MutableState<Offset?> = remember { mutableStateOf(null) }
    DisposableEffect(Unit) {
        val manager = CMMotionManager()
        if (manager.accelerometerAvailable) {
            manager.accelerometerUpdateInterval = 1.0 / 60.0
            manager.startAccelerometerUpdatesToQueue(NSOperationQueue.mainQueue) { data, _ ->
                data?.acceleration?.useContents {
                    // iOS : y vers le haut, en g. Écran : y vers le bas.
                    val v = Offset(x.toFloat(), -y.toFloat())
                    val d = sqrt(v.x * v.x + v.y * v.y)
                    target.value = if (d > 1f) v / d else v
                }
            }
        }
        onDispose { manager.stopAccelerometerUpdates() }
    }
    return target
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Pas de bouton retour système sur iOS.
}

actual fun photoModel(uri: String): Any = "file://" + IosPhotoStore.absolutePath(uri)
