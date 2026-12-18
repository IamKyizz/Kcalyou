package com.kyizz.kcalyou.platform

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.kyizz.kcalyou.data.local.GalleryCleanupEntity
import com.kyizz.kcalyou.ui.MainViewModel
import com.kyizz.kcalyou.util.ImageUtils

actual object PlatformInfo {
    actual val dynamicColorAvailable: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    actual val dynamicColorSubtitle: String =
        if (dynamicColorAvailable) "Utiliser les couleurs de ton fond d'écran." else "Disponible à partir d'Android 12."

    actual val galleryCleanupSubtitle: String =
        "Le lendemain, la copie dans l'app est effacée et l'original t'est proposé pour la corbeille (récupérable 30 jours)." +
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) " La corbeille nécessite Android 11." else ""

    actual val notificationPermissionInApp: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

@Composable
actual fun rememberMediaActions(viewModel: MainViewModel): MediaActions {
    val context = LocalContext.current
    var pendingCaptureUri by rememberSaveable { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        pendingCaptureUri = null
        if (success && uri != null) viewModel.onPhotoSelected(uri, fromGallery = false) else ImageUtils.clearCaptureTemp(context)
    }

    fun launchCamera() {
        val uri = ImageUtils.createCaptureUri(context)
        pendingCaptureUri = uri.toString()
        try {
            takePictureLauncher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            pendingCaptureUri = null
            viewModel.onPermissionDenied("Aucune application appareil photo n'est disponible. Choisis une photo dans la galerie.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            viewModel.onPermissionDenied("L'accès à l'appareil photo est nécessaire pour analyser une photo. Autorise-le dans les réglages.")
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.onPhotoSelected(uri.toString(), fromGallery = true) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startRecording()
        } else {
            viewModel.onPermissionDenied("L'accès au micro est nécessaire pour l'ajout vocal. Autorise-le dans les réglages.")
        }
    }

    fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    // Ménage de la galerie (lendemain) : corbeille MediaStore (Android 11+).
    var pendingTrash by remember { mutableStateOf<List<GalleryCleanupEntity>>(emptyList()) }
    val trashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onGalleryCleanupHandled(pendingTrash, trashed = result.resultCode == Activity.RESULT_OK)
        pendingTrash = emptyList()
    }

    return MediaActions(
        takePhoto = {
            if (hasPermission(Manifest.permission.CAMERA)) launchCamera()
            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        pickFromGallery = {
            pickImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        startRecording = {
            if (hasPermission(Manifest.permission.RECORD_AUDIO)) viewModel.startRecording()
            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        },
        openAppSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        },
        trashGalleryPhotos = { items ->
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || pendingTrash.isNotEmpty()) {
                if (pendingTrash.isEmpty()) viewModel.onGalleryCleanupHandled(items, trashed = false)
            } else {
                try {
                    val uris = items.map { Uri.parse(it.uri) }
                    val request = MediaStore.createTrashRequest(context.contentResolver, uris, true)
                    pendingTrash = items
                    trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                } catch (e: Exception) {
                    // Photo introuvable (déjà supprimée, déplacée…) : rien à proposer.
                    pendingTrash = emptyList()
                    viewModel.onGalleryCleanupHandled(items, trashed = false)
                }
            }
        }
    )
}

/** Les notifications sont autorisées (permission Android 13+ et réglage de l'app). */
fun canNotify(context: android.content.Context): Boolean {
    val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
}

@Composable
actual fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        currentOnResult(granted)
    }
    return remember(launcher) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                currentOnResult(true)
            }
        }
    }
}

@Composable
actual fun rememberNotificationSettingsOpener(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

@Composable
actual fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

/**
 * Accéléromètre : secouer le téléphone fait gigoter les pupilles de Pierrot. Écouteur actif
 * seulement quand l'app est visible.
 */
@Composable
actual fun rememberGravityTarget(): State<Offset?> {
    val context = LocalContext.current
    val target: MutableState<Offset?> = remember { mutableStateOf(null) }
    LifecycleStartEffect(Unit) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = -event.values[0] / SensorManager.GRAVITY_EARTH
                val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                val v = Offset(gx, gy)
                val d = v.getDistance()
                target.value = if (d > 1f) v / d else v
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onStopOrDispose { manager?.unregisterListener(listener) }
    }
    return target
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

actual fun photoModel(uri: String): Any = uri
