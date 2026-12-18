package com.kyizz.kcalyou.ui.dashboard

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.data.local.GalleryCleanupEntity
import com.kyizz.kcalyou.ui.mascot.Pierrot
import com.kyizz.kcalyou.ui.mascot.PierrotMascot
import com.kyizz.kcalyou.ui.mascot.PierrotSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.mutableIntStateOf
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.ui.MainUiState
import com.kyizz.kcalyou.ui.MainViewModel
import com.kyizz.kcalyou.ui.UiEvent
import com.kyizz.kcalyou.ui.addmeal.AddMealActions
import com.kyizz.kcalyou.ui.addmeal.AddMealSheetContent
import com.kyizz.kcalyou.ui.components.CaloriesCard
import com.kyizz.kcalyou.ui.components.MacrosRow
import com.kyizz.kcalyou.ui.components.WeekCard
import com.kyizz.kcalyou.ui.onboarding.TutorialOverlay
import com.kyizz.kcalyou.ui.onboarding.TutorialSteps
import com.kyizz.kcalyou.ui.onboarding.TutorialTarget
import com.kyizz.kcalyou.ui.onboarding.rememberTutorialTargetsState
import com.kyizz.kcalyou.ui.onboarding.tutorialTarget
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.util.DateUtils
import com.kyizz.kcalyou.util.ImageUtils
import kotlinx.coroutines.launch

/** Snackbar typée pour distinguer les erreurs (couleur d'erreur) des confirmations. */
private data class KcalSnackbarVisuals(
    override val message: String,
    val isError: Boolean,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = isError,
    override val duration: SnackbarDuration = if (isError) SnackbarDuration.Long else SnackbarDuration.Short
) : SnackbarVisuals

// Index des éléments de la LazyColumn (utilisés par la visite guidée pour faire défiler).
private const val INDEX_CALORIES = 0
private const val INDEX_MACROS = 1
private const val INDEX_WEEK = 2
private const val INDEX_MEALS_HEADER = 3
private const val INDEX_ACTIVITY = 8 // après l'en-tête des repas et les 4 cartes de repas

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenProgress: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val addState by viewModel.addMealState.collectAsStateWithLifecycle()
    val activityForm by viewModel.activityForm.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = KcalTheme.colors

    // ------------------------------------------------------------------ Snackbars
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(KcalSnackbarVisuals(event.message, event.isError))
                }
            }
        }
    }

    // ------------------------------------------------------------------ Caméra / galerie / micro
    var pendingCaptureUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        pendingCaptureUri = null
        if (success && uri != null) viewModel.onPhotoSelected(uri, fromGallery = false) else ImageUtils.clearCaptureTemp(context)
    }

    fun launchCamera() {
        val uri = ImageUtils.createCaptureUri(context)
        pendingCaptureUri = uri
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
    ) { uri -> if (uri != null) viewModel.onPhotoSelected(uri, fromGallery = true) }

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

    val sheetActions = AddMealActions(
        onModeChange = viewModel::setAddMode,
        onTextChange = viewModel::onTextChanged,
        onAnalyzeText = viewModel::analyzeText,
        onTakePhoto = {
            if (hasPermission(Manifest.permission.CAMERA)) launchCamera()
            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        onPickFromGallery = {
            pickImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onStartRecording = {
            if (hasPermission(Manifest.permission.RECORD_AUDIO)) viewModel.startRecording()
            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        },
        onStopRecording = viewModel::stopRecordingAndAnalyze,
        onCancelRecording = viewModel::cancelRecording,
        onOpenSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        },
        onClearError = viewModel::clearAddMealError,
        onClose = viewModel::dismissAddMeal,
        onPhotoNoteChange = viewModel::onPhotoNoteChanged,
        onRemovePhotoVoice = viewModel::removePhotoVoice,
        onAnalyzePhoto = viewModel::analyzePendingPhoto,
        onToggleReviewEdit = viewModel::toggleReviewEditing,
        onReviewChange = viewModel::onReviewChanged,
        onRecomputeCalories = viewModel::recomputeReviewCalories,
        onRetry = viewModel::retryFromReview,
        onConfirm = viewModel::confirmReview,
        onRestoreDraft = viewModel::restoreDraft,
        onDiscardDraft = viewModel::discardDraft,
        onOpenDuplicate = viewModel::openDuplicate,
        onSelectDuplicateDay = viewModel::selectDuplicateDay,
        onBackToDuplicateDays = viewModel::backToDuplicateDays,
        onDuplicateMeal = viewModel::duplicateMeal
    )

    // ------------------------------------------------------------------ Ménage de la galerie (lendemain)
    val dueGallery by viewModel.dueGalleryCleanup.collectAsStateWithLifecycle()
    var galleryPromptDismissed by rememberSaveable { mutableStateOf(false) }
    var pendingTrash by remember { mutableStateOf<List<GalleryCleanupEntity>>(emptyList()) }
    val trashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onGalleryCleanupHandled(pendingTrash, trashed = result.resultCode == android.app.Activity.RESULT_OK)
        pendingTrash = emptyList()
    }
    fun launchGalleryTrash(items: List<GalleryCleanupEntity>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            viewModel.onGalleryCleanupHandled(items, trashed = false)
            return
        }
        try {
            val uris = items.map { Uri.parse(it.uri) }
            val request = MediaStore.createTrashRequest(context.contentResolver, uris, true)
            pendingTrash = items
            trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } catch (e: Exception) {
            // Photo introuvable (déjà supprimée, déplacée…) : rien à proposer.
            viewModel.onGalleryCleanupHandled(items, trashed = false)
        }
    }

    // ------------------------------------------------------------------ ModalBottomSheet animé
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sheetMealType by remember { mutableStateOf<MealType?>(null) }
    LaunchedEffect(addState.selectedMealType) {
        val selected = addState.selectedMealType
        if (selected != null) {
            sheetMealType = selected
        } else if (sheetMealType != null) {
            // Fermeture programmatique (repas ajouté) : animation de sortie avant de retirer la modale.
            sheetState.hide()
            sheetMealType = null
        }
    }

    // ------------------------------------------------------------------ Suppression confirmée
    var mealToDelete by remember { mutableStateOf<MealEntity?>(null) }

    // ------------------------------------------------------------------ Fiche détail d'un repas
    var detailMealId by rememberSaveable { mutableStateOf<Long?>(null) }
    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Le repas est relu depuis l'état : la fiche se met à jour (déplacement) et se ferme s'il est supprimé.
    val detailMeal = detailMealId?.let { id ->
        state.mealsByType.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }
    }
    LaunchedEffect(detailMealId, detailMeal, state.isLoading) {
        if (detailMealId != null && detailMeal == null && !state.isLoading) detailMealId = null
    }
    fun closeDetail() {
        scope.launch { detailSheetState.hide() }.invokeOnCompletion { detailMealId = null }
    }

    // ------------------------------------------------------------------ Visite guidée
    val tutorialTargets = rememberTutorialTargetsState()
    var tutorialStep by rememberSaveable { mutableIntStateOf(0) }
    val showTutorial = state.needsTutorial
    val listState = rememberLazyListState()

    LaunchedEffect(showTutorial, tutorialStep) {
        if (!showTutorial) return@LaunchedEffect
        if (!state.isViewingToday) viewModel.goToToday()
        val index = when (TutorialSteps[tutorialStep.coerceIn(0, TutorialSteps.lastIndex)].target) {
            TutorialTarget.CALORIES -> INDEX_CALORIES
            TutorialTarget.MACROS -> INDEX_MACROS
            TutorialTarget.WEEK -> INDEX_WEEK
            TutorialTarget.MEALS -> INDEX_MEALS_HEADER
            TutorialTarget.ACTIVITY -> INDEX_ACTIVITY
            // En-tête : toujours visible, on remonte en haut de la liste
            TutorialTarget.PIERROT, TutorialTarget.TOOLS -> 0
        }
        listState.animateScrollToItem(index)
    }

    val user = state.user
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
    ) {
        if (user == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }

        Scaffold(
            containerColor = colors.screenBackground,
            contentColor = MaterialTheme.colorScheme.onSurface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                DashboardTopBar(
                    state = state,
                    onGoToToday = viewModel::goToToday,
                    onOpenProgress = onOpenProgress,
                    onOpenSettings = onOpenSettings,
                    pierrotModifier = Modifier.tutorialTarget(tutorialTargets, TutorialTarget.PIERROT),
                    toolsModifier = Modifier.tutorialTarget(tutorialTargets, TutorialTarget.TOOLS)
                )
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    val isError = (data.visuals as? KcalSnackbarVisuals)?.isError == true
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.inverseSurface,
                        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface,
                        dismissActionContentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface
                    )
                }
            }
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = 32.dp
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "calories") {
                    CaloriesCard(
                        consumed = state.totals.calories,
                        target = user.caloriesCibles,
                        bonus = state.bonusKcal,
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .tutorialTarget(tutorialTargets, TutorialTarget.CALORIES)
                    )
                }
                item(key = "macros") {
                    MacrosRow(
                        totals = state.totals,
                        proteinesCibles = user.proteinesCibles,
                        glucidesCibles = user.glucidesCibles,
                        lipidesCibles = user.lipidesCibles,
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .tutorialTarget(tutorialTargets, TutorialTarget.MACROS)
                    )
                }
                item(key = "week") {
                    WeekCard(
                        week = state.week,
                        weekLabel = state.weekLabel,
                        canGoToNextWeek = state.canGoToNextWeek,
                        onPreviousWeek = viewModel::showPreviousWeek,
                        onNextWeek = viewModel::showNextWeek,
                        onSelectDay = viewModel::selectDate,
                        modifier = Modifier
                            .padding(bottom = 20.dp)
                            .tutorialTarget(tutorialTargets, TutorialTarget.WEEK)
                    )
                }
                item(key = "mealsHeader") {
                    Text(
                        text = if (state.isViewingToday) "Repas du jour" else "Repas · ${DateUtils.relativeLabel(state.selectedDate, state.today)}",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                    )
                }
                MealType.entries.forEach { type ->
                    item(key = "meal_${type.name}") {
                        MealSectionCard(
                            type = type,
                            meals = state.mealsByType[type].orEmpty(),
                            totalKcal = state.caloriesFor(type),
                            onAdd = { viewModel.openAddMeal(type) },
                            onMealClick = { meal -> detailMealId = meal.id },
                            onDelete = { meal -> mealToDelete = meal },
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .then(
                                    if (type == MealType.PETIT_DEJ) {
                                        Modifier.tutorialTarget(tutorialTargets, TutorialTarget.MEALS)
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
                item(key = "activity") {
                    ActivitySectionCard(
                        activities = state.activities,
                        totalKcal = state.activityKcal,
                        bonusKcal = state.bonusKcal,
                        bonusEnabled = state.settings.bonusActivite,
                        onAdd = viewModel::openAddActivity,
                        onActivityClick = viewModel::openEditActivity,
                        modifier = Modifier
                            .padding(top = 8.dp, bottom = 12.dp)
                            .tutorialTarget(tutorialTargets, TutorialTarget.ACTIVITY)
                    )
                }
            }
        }

        if (showTutorial) {
            TutorialOverlay(
                stepIndex = tutorialStep,
                targets = tutorialTargets,
                onNext = {
                    if (tutorialStep < TutorialSteps.lastIndex) {
                        tutorialStep++
                    } else {
                        viewModel.completeTutorial()
                    }
                },
                onSkip = viewModel::completeTutorial
            )
        }
    }

    // ------------------------------------------------------------------ Modale d'activité physique
    if (activityForm.visible) {
        val activitySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissActivity,
            sheetState = activitySheetState,
            // La modale s'arrête sous la barre d'état : sa poignée ne passe plus derrière l'encoche.
            modifier = Modifier.statusBarsPadding(),
            containerColor = colors.cardBackground,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ActivitySheetContent(
                state = activityForm,
                actions = ActivityActions(
                    onSport = viewModel::setActivitySport,
                    onDescription = viewModel::setActivityDescription,
                    onDuration = viewModel::setActivityDuration,
                    onIntensity = viewModel::setActivityIntensity,
                    onCalories = viewModel::onActivityCaloriesChanged,
                    onEstimate = viewModel::estimateActivityCalories,
                    onManualEntry = viewModel::enableManualActivityEntry,
                    onSave = viewModel::saveActivity,
                    onDelete = {
                        state.activities.firstOrNull { it.id == activityForm.editingId }?.let(viewModel::deleteActivity)
                    },
                    onClose = {
                        scope.launch { activitySheetState.hide() }.invokeOnCompletion { viewModel.dismissActivity() }
                    }
                )
            )
        }
    }

    val currentSheetType = sheetMealType
    if (currentSheetType != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissAddMeal,
            sheetState = sheetState,
            modifier = Modifier.statusBarsPadding(),
            containerColor = colors.cardBackground,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            AddMealSheetContent(
                mealType = currentSheetType,
                state = addState,
                actions = sheetActions
            )
        }
    }

    if (detailMeal != null && user != null) {
        ModalBottomSheet(
            onDismissRequest = { detailMealId = null },
            sheetState = detailSheetState,
            modifier = Modifier.statusBarsPadding(),
            containerColor = colors.cardBackground,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            MealDetailContent(
                meal = detailMeal,
                user = user,
                onMove = { type -> viewModel.moveMeal(detailMeal, type) },
                onSaveValues = { review -> viewModel.updateMealValues(detailMeal, review) },
                onDelete = { mealToDelete = detailMeal },
                onClose = { closeDetail() }
            )
        }
    }

    // Proposition de mettre à la corbeille les photos de galerie utilisées les jours précédents.
    val galleryItems = dueGallery
    if (galleryItems.isNotEmpty() && !galleryPromptDismissed && !showTutorial &&
        state.settings.nettoyageGalerie && pendingTrash.isEmpty() && sheetMealType == null
    ) {
        AlertDialog(
            onDismissRequest = { galleryPromptDismissed = true },
            icon = { Text("🧹", fontSize = 28.sp) },
            title = { Text("Petit ménage dans ta galerie ?") },
            text = {
                Text(
                    "Tu as utilisé ${galleryItems.size} photo${if (galleryItems.size > 1) "s" else ""} de ta galerie pour noter tes repas. " +
                        "Les mettre à la corbeille ? Android va te demander de confirmer, et elles resteront récupérables 30 jours."
                )
            },
            confirmButton = {
                TextButton(onClick = { launchGalleryTrash(galleryItems) }) { Text("Mettre à la corbeille") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.onGalleryCleanupHandled(galleryItems, trashed = false)
                }) { Text("Les garder") }
            }
        )
    }

    mealToDelete?.let { meal ->
        AlertDialog(
            onDismissRequest = { mealToDelete = null },
            title = { Text("Supprimer ce repas ?") },
            text = { Text("« ${meal.nom} » (${meal.calories} kcal) sera définitivement retiré de ton historique.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMeal(meal)
                    mealToDelete = null
                }) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { mealToDelete = null }) { Text("Annuler") }
            }
        )
    }
}

/**
 * En-tête sans nom d'application : uniquement Pierrot et sa bulle. La bulle contient la salutation
 * et une réplique qui dépend de l'état de l'objectif ; elle change toute seule toutes les 9 s ou
 * quand on touche Pierrot (qui sursaute).
 */
@Composable
internal fun DashboardTopBar(
    state: MainUiState,
    onGoToToday: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    pierrotModifier: Modifier = Modifier,
    toolsModifier: Modifier = Modifier
) {
    val colors = KcalTheme.colors
    var taps by remember { mutableIntStateOf(0) }
    var rotation by remember { mutableIntStateOf(0) }
    val lines = PierrotSpeech.lines(state)
    LaunchedEffect(lines) {
        while (true) {
            kotlinx.coroutines.delay(9_000)
            rotation++
        }
    }
    val bubbleText = lines.getOrElse((taps + rotation) % lines.size.coerceAtLeast(1)) { "" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.screenBackground)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = pierrotModifier
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClickLabel = "Faire réagir ${Pierrot.NAME}") { taps++ }
                    .semantics { contentDescription = "${Pierrot.NAME}, ${state.pierrotMood.label}" }
            ) {
                PierrotMascot(mood = state.pierrotMood, size = 76.dp, tapCount = taps)
            }
            Spacer(Modifier.width(4.dp))
            // Bulle de Pierrot : coin supérieur gauche pointu, tourné vers lui
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
                color = colors.cardBackground,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 10.dp)
                    .clickable { taps++ }
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(
                        text = state.greeting,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedContent(
                        targetState = bubbleText,
                        transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                        label = "pierrotBubble"
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.muted
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            // Accès rapides : progression (poids, composition) et réglages, empilés
            Column(modifier = toolsModifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onOpenProgress,
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardBackground,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.MonitorWeight, contentDescription = "Progression")
                    }
                }
                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardBackground,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Réglages")
                    }
                }
            }
        }
        AnimatedVisibility(visible = !state.isViewingToday) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, top = 8.dp)
            ) {
                Text(
                    text = "Historique · ${DateUtils.fullLabel(state.selectedDate)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = onGoToToday,
                    label = { Text("Aujourd'hui") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Today,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize)
                        )
                    }
                )
            }
        }
    }
}