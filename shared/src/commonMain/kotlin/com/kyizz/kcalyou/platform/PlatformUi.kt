package com.kyizz.kcalyou.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import com.kyizz.kcalyou.data.local.GalleryCleanupEntity
import com.kyizz.kcalyou.ui.MainViewModel

/** Différences d'affichage entre Android et iOS. */
expect object PlatformInfo {
    /** Couleurs Material You (fond d'écran) disponibles. */
    val dynamicColorAvailable: Boolean

    /** Sous-titre du réglage Material You. */
    val dynamicColorSubtitle: String

    /** Sous-titre du réglage de nettoyage des photos de galerie. */
    val galleryCleanupSubtitle: String

    /** La permission de notification se demande dans l'app (sinon : réglages du téléphone). */
    val notificationPermissionInApp: Boolean
}

/** Actions qui ouvrent l'appareil photo, la galerie, le micro ou les réglages du téléphone. */
class MediaActions(
    val takePhoto: () -> Unit,
    val pickFromGallery: () -> Unit,
    val startRecording: () -> Unit,
    val openAppSettings: () -> Unit,
    /** Propose de mettre à la corbeille les originaux de la galerie (Android uniquement). */
    val trashGalleryPhotos: (List<GalleryCleanupEntity>) -> Unit
)

/** Lanceurs caméra / galerie / micro (avec les demandes de permission). */
@Composable
expect fun rememberMediaActions(viewModel: MainViewModel): MediaActions

/**
 * Demande la permission de notification si nécessaire, puis appelle [onResult] avec true si les
 * notifications sont autorisées.
 */
@Composable
expect fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit

/** Ouvre les réglages de notification de l'app. */
@Composable
expect fun rememberNotificationSettingsOpener(): () -> Unit

/** Palette Material You (Android 12+), null si indisponible. */
@Composable
expect fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme?

/**
 * Direction "vers le bas" lue par l'accéléromètre (écran : x à droite, y vers le bas), dans le
 * disque unité. Null si indisponible.
 */
@Composable
expect fun rememberGravityTarget(): State<Offset?>

/** Bouton / geste retour du système (Android) ; sans effet sur iOS. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Modèle Coil pour afficher une photo de repas enregistrée (URI stockée dans Room). */
expect fun photoModel(uri: String): Any
