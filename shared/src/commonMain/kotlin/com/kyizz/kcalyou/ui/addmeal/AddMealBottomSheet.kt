package com.kyizz.kcalyou.ui.addmeal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.platform.photoModel
import com.kyizz.kcalyou.platform.AudioRecorder
import com.kyizz.kcalyou.util.now
import com.kyizz.kcalyou.util.pad2
import kotlinx.datetime.LocalDate
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.ui.AddMealUiState
import com.kyizz.kcalyou.ui.AddMode
import com.kyizz.kcalyou.ui.MealReview
import com.kyizz.kcalyou.ui.components.MealReviewCard
import androidx.compose.material.icons.rounded.Check
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.ui.DuplicateState
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.util.DateUtils
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight

/** Actions déclenchées depuis la modale d'ajout (câblées au ViewModel par le Dashboard). */
data class AddMealActions(
    val onModeChange: (AddMode) -> Unit,
    val onTextChange: (String) -> Unit,
    val onAnalyzeText: () -> Unit,
    val onTakePhoto: () -> Unit,
    val onPickFromGallery: () -> Unit,
    val onStartRecording: () -> Unit,
    val onStopRecording: () -> Unit,
    val onCancelRecording: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onClearError: () -> Unit,
    val onClose: () -> Unit,
    // Étape photo : précisions facultatives
    val onPhotoNoteChange: (String) -> Unit,
    val onRemovePhotoVoice: () -> Unit,
    val onAnalyzePhoto: () -> Unit,
    // Étape de validation
    val onToggleReviewEdit: () -> Unit,
    val onReviewChange: (MealReview) -> Unit,
    val onRecomputeCalories: () -> Unit,
    val onRetry: () -> Unit,
    val onConfirm: () -> Unit,
    // Brouillon
    val onRestoreDraft: () -> Unit,
    val onDiscardDraft: () -> Unit,
    // Duplication d'un repas déjà noté
    val onOpenDuplicate: () -> Unit,
    val onSelectDuplicateDay: (LocalDate) -> Unit,
    val onBackToDuplicateDays: () -> Unit,
    val onDuplicateMeal: (com.kyizz.kcalyou.data.local.MealEntity) -> Unit
)

private val TextSuggestions = listOf(
    "2 œufs au plat et une tranche de pain complet",
    "Bol de céréales avec du lait demi-écrémé",
    "Sandwich jambon-beurre",
    "Salade César au poulet",
    "Assiette de pâtes bolognaise"
)

/**
 * Contenu du ModalBottomSheet : choix du mode (Photo / Texte / Vocal), saisie, analyse en cours
 * et erreurs. Placé dans le ModalBottomSheet par le Dashboard.
 */
@Composable
fun AddMealSheetContent(
    mealType: MealType,
    state: AddMealUiState,
    actions: AddMealActions
) {
    val canGoBack = state.mode != AddMode.CHOIX && !state.isAnalyzing && !state.isRecording

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        // En-tête
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canGoBack) {
                IconButton(onClick = {
                    when {
                        state.mode == AddMode.RESULT -> actions.onRetry()
                        state.mode == AddMode.DUPLIQUER && state.duplicate.day != null -> actions.onBackToDuplicateDays()
                        else -> actions.onModeChange(AddMode.CHOIX)
                    }
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Ajouter un repas", style = MaterialTheme.typography.labelLarge, color = KcalTheme.colors.muted)
                Text("${mealType.emoji}  ${mealType.label}", style = MaterialTheme.typography.headlineSmall)
            }
            IconButton(onClick = actions.onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Fermer")
            }
        }

        Spacer(Modifier.height(16.dp))

        AnimatedContent(
            targetState = if (state.isAnalyzing) null else state.mode,
            transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(150))) },
            label = "addMealMode"
        ) { mode ->
            when (mode) {
                null -> AnalyzingContent(state.analyzingLabel)
                AddMode.CHOIX -> Column {
                    state.draftPreview?.let { preview ->
                        DraftBanner(preview, actions)
                        Spacer(Modifier.height(12.dp))
                    }
                    ChoiceContent(actions)
                }
                AddMode.TEXTE -> TextContent(state, actions)
                AddMode.VOCAL -> VoiceContent(state, actions)
                AddMode.PHOTO -> PhotoDetailsContent(state, actions)
                AddMode.DUPLIQUER -> DuplicateContent(state.duplicate, actions)
                AddMode.RESULT -> ReviewContent(state, actions)
            }
        }

        AnimatedVisibility(
            visible = state.errorMessage != null && !state.isAnalyzing,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            ErrorCard(
                message = state.errorMessage.orEmpty(),
                showSettings = state.permissionDenied,
                onOpenSettings = actions.onOpenSettings,
                onDismiss = actions.onClearError
            )
        }
    }
}

// ---------------------------------------------------------------------- Choix du mode

/** Bandeau "Saisie non terminée" : reprendre ou effacer le brouillon. */
@Composable
private fun DraftBanner(preview: String, actions: AddMealActions) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(KcalTheme.colors.selectedContainer)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Text("📝", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Saisie non terminée", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(preview, style = MaterialTheme.typography.bodySmall, color = KcalTheme.colors.muted, maxLines = 2)
        }
        TextButton(onClick = actions.onRestoreDraft) { Text("Reprendre", fontWeight = FontWeight.Bold) }
        IconButton(onClick = actions.onDiscardDraft) {
            Icon(Icons.Rounded.Close, contentDescription = "Effacer le brouillon")
        }
    }
}

/** Résultat de l'IA à valider, modifiable d'un coup avec le crayon. */
@Composable
private fun ReviewContent(state: AddMealUiState, actions: AddMealActions) {
    val review = state.review ?: return
    Column {
        state.reviewPhoto?.let { photo ->
            Image(
                bitmap = photo,
                contentDescription = "Photo du repas",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(12.dp))
        }
        MealReviewCard(
            review = review,
            editing = state.isEditingReview,
            onChange = actions.onReviewChange,
            onToggleEdit = actions.onToggleReviewEdit,
            onRecomputeCalories = actions.onRecomputeCalories
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (state.reviewFromMode == AddMode.DUPLIQUER) {
                "Copie exacte du repas choisi : touche le crayon pour ajuster les quantités."
            } else {
                "Vérifie le résultat : touche le crayon pour tout corriger d'un coup."
            },
            style = MaterialTheme.typography.bodySmall,
            color = KcalTheme.colors.muted
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = actions.onRetry,
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier.weight(1f)
            ) { Text(if (state.reviewFromMode == AddMode.DUPLIQUER) "Autre repas" else "Réessayer") }
            Button(
                onClick = actions.onConfirm,
                enabled = review.isValid(),
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier.weight(1.6f)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Valider et ajouter", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun ChoiceContent(actions: AddMealActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Photo : appareil photo ou galerie
        ModeTile(
            emoji = "📷",
            title = "Photo",
            description = "Photographie ton assiette, l'IA reconnaît les aliments et les portions.",
            onClick = actions.onTakePhoto
        ) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = actions.onTakePhoto,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Appareil photo")
                }
                FilledTonalButton(
                    onClick = actions.onPickFromGallery,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Galerie")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ModeTile(
                emoji = "✍️",
                title = "Texte",
                description = "Décris ce que tu as mangé.",
                onClick = { actions.onModeChange(AddMode.TEXTE) },
                modifier = Modifier.weight(1f)
            )
            ModeTile(
                emoji = "🎙️",
                title = "Vocal",
                description = "Dicte ton repas à voix haute.",
                onClick = { actions.onModeChange(AddMode.VOCAL) },
                modifier = Modifier.weight(1f)
            )
        }
        // Petit bouton : reprendre un repas déjà noté, sans passer par l'IA
        OutlinedButton(
            onClick = actions.onOpenDuplicate,
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Dupliquer un repas", style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ---------------------------------------------------------------------- Duplication

/** Choix du jour, puis du repas à recopier (aucun appel à l'IA). */
@Composable
private fun DuplicateContent(dup: DuplicateState, actions: AddMealActions) {
    val colors = KcalTheme.colors
    val today = LocalDate.now()
    Column {
        val day = dup.day
        Text(
            if (day == null) "Quel jour ?" else DateUtils.relativeLabel(day, today),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (day == null) "Choisis le jour du repas à dupliquer." else "Choisis le repas à recopier.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Spacer(Modifier.height(12.dp))
        when {
            dup.isLoading -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) { CircularProgressIndicator(trackColor = colors.ringTrack) }
            day == null && dup.days.isEmpty() -> Text(
                "Aucun repas noté ces deux derniers mois.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            day == null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dup.days.forEach { d ->
                    val date = DateUtils.fromStorage(d.dateJour)
                    DuplicateRow(
                        leading = { Text("📅", fontSize = 20.sp) },
                        title = DateUtils.relativeLabel(date, today),
                        subtitle = "${d.nb} repas · ${formatKcal(d.calories)} kcal",
                        onClick = { actions.onSelectDuplicateDay(date) }
                    )
                }
            }
            dup.meals.isEmpty() -> Text(
                "Aucun repas ce jour-là.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dup.meals.forEach { meal ->
                    DuplicateRow(
                        leading = {
                            if (meal.photoUri != null) {
                                coil3.compose.AsyncImage(
                                    model = photoModel(meal.photoUri),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Text(meal.momentRepas.emoji, fontSize = 22.sp)
                            }
                        },
                        title = meal.nom,
                        subtitle = "${meal.momentRepas.label} · ${formatKcal(meal.calories)} kcal · P ${meal.proteines} · G ${meal.glucides} · L ${meal.lipides}",
                        onClick = { actions.onDuplicateMeal(meal) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DuplicateRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, KcalTheme.colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) { leading() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = KcalTheme.colors.muted, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = KcalTheme.colors.muted)
    }
}

@Composable
private fun ModeTile(
    emoji: String,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {}
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, KcalTheme.colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(emoji, fontSize = 30.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(description, style = MaterialTheme.typography.bodySmall, color = KcalTheme.colors.muted)
        extra()
    }
}

// ---------------------------------------------------------------------- Texte

@Composable
private fun TextContent(state: AddMealUiState, actions: AddMealActions) {
    val canAnalyze = state.text.trim().length >= 3
    Column {
        OutlinedTextField(
            value = state.text,
            onValueChange = actions.onTextChange,
            placeholder = { Text("Ex. : 2 œufs au plat et une tranche de pain complet") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { if (canAnalyze) actions.onAnalyzeText() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Text("Idées", style = MaterialTheme.typography.labelMedium, color = KcalTheme.colors.muted)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TextSuggestions) { suggestion ->
                SuggestionChip(
                    onClick = { actions.onTextChange(suggestion) },
                    label = { Text(suggestion) }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = actions.onAnalyzeText,
            enabled = canAnalyze,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Analyser", style = MaterialTheme.typography.titleMedium)
        }
    }
}

// ---------------------------------------------------------------------- Photo + précisions

/**
 * Après la prise de photo : aperçu, précision écrite et/ou vocale FACULTATIVES.
 * Un seul bouton : "Passer et analyser la photo" sans précision, "Analyser avec mes précisions" sinon.
 */
@Composable
private fun PhotoDetailsContent(state: AddMealUiState, actions: AddMealActions) {
    val preview = state.photoPreview
    if (state.isPreparingPhoto || preview == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            CircularProgressIndicator(trackColor = KcalTheme.colors.ringTrack)
        }
        return
    }

    val colors = KcalTheme.colors
    val recordColor = MaterialTheme.colorScheme.error

    Column {
        Image(
            bitmap = preview,
            contentDescription = "Photo du repas",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(22.dp))
        )

        Spacer(Modifier.height(16.dp))
        Text("Des précisions ?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Facultatif : quantités, ingrédients cachés, cuisson, sauce… L'IA en tiendra compte.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = state.photoNote,
            onValueChange = actions.onPhotoNoteChange,
            placeholder = { Text("Ex. : environ 200 g de pâtes, sauce à part, sans fromage") },
            enabled = !state.isRecording,
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { actions.onAnalyzePhoto() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        // Précision vocale : enregistrer / en cours / jointe
        when {
            state.isRecording -> {
                val pulse = rememberInfiniteTransition(label = "noteRec")
                val dotAlpha by pulse.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.3f,
                    animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
                    label = "noteRecDot"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(recordColor.copy(alpha = 0.12f))
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .scale(1f + state.amplitude * 0.8f)
                            .clip(CircleShape)
                            .background(recordColor.copy(alpha = dotAlpha))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${formatDuration(state.recordingElapsedMs)} / ${formatDuration(AudioRecorder.MAX_DURATION_MS.toLong())}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = recordColor,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = actions.onCancelRecording) {
                        Icon(Icons.Rounded.Close, contentDescription = "Annuler l'enregistrement")
                    }
                    Button(
                        onClick = actions.onStopRecording,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = recordColor)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Terminer")
                    }
                }
            }
            state.photoVoiceDurationMs > 0L -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.selectedContainer)
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Précision vocale · ${formatDuration(state.photoVoiceDurationMs)}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = actions.onRemovePhotoVoice) {
                        Icon(Icons.Rounded.Close, contentDescription = "Retirer la précision vocale")
                    }
                }
            }
            else -> {
                OutlinedButton(
                    onClick = actions.onStartRecording,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ajouter une précision vocale")
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = actions.onAnalyzePhoto,
            enabled = !state.isRecording,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.hasPhotoDetails) "Analyser avec mes précisions" else "Passer et analyser la photo",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

// ---------------------------------------------------------------------- Vocal

@Composable
private fun VoiceContent(state: AddMealUiState, actions: AddMealActions) {
    val recordColor = MaterialTheme.colorScheme.error
    val idleColor = MaterialTheme.colorScheme.primary
    val buttonColor = if (state.isRecording) recordColor else idleColor

    val level by animateFloatAsState(
        targetValue = if (state.isRecording) state.amplitude else 0f,
        animationSpec = tween(90),
        label = "micLevel"
    )
    val pulse = rememberInfiniteTransition(label = "micPulse")
    val breathing by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "micBreath"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
            if (state.isRecording) {
                // Halos qui réagissent au volume de la voix
                Box(
                    Modifier
                        .size(120.dp)
                        .scale(breathing + level * 0.6f)
                        .clip(CircleShape)
                        .background(recordColor.copy(alpha = 0.12f))
                )
                Box(
                    Modifier
                        .size(104.dp)
                        .scale(1f + level * 0.3f)
                        .clip(CircleShape)
                        .background(recordColor.copy(alpha = 0.22f))
                )
            }
            Surface(
                onClick = if (state.isRecording) actions.onStopRecording else actions.onStartRecording,
                shape = CircleShape,
                color = buttonColor,
                shadowElevation = 6.dp,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (state.isRecording) "Arrêter et analyser" else "Démarrer l'enregistrement",
                        tint = if (state.isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }

        if (state.isRecording) {
            Text(
                text = "${formatDuration(state.recordingElapsedMs)} / ${formatDuration(AudioRecorder.MAX_DURATION_MS.toLong())}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = recordColor
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Enregistrement en cours… décris ton repas",
                style = MaterialTheme.typography.bodyMedium,
                color = KcalTheme.colors.muted
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = actions.onCancelRecording,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Annuler")
                }
                Button(
                    onClick = actions.onStopRecording,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = recordColor),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stop & Analyser", style = MaterialTheme.typography.titleSmall)
                }
            }
        } else {
            Text("Appuie sur le micro et parle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Ex. : « Ce midi, une assiette de riz avec du poulet et des haricots verts »",
                style = MaterialTheme.typography.bodyMedium,
                color = KcalTheme.colors.muted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = actions.onStartRecording,
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Commencer l'enregistrement", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "${totalSeconds / 60}:${pad2((totalSeconds % 60).toInt())}"
}

// ---------------------------------------------------------------------- Analyse / erreurs

@Composable
private fun AnalyzingContent(label: String) {
    val pulse = rememberInfiniteTransition(label = "analyzing")
    val scale by pulse.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "analyzingScale"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
            CircularProgressIndicator(
                modifier = Modifier.size(96.dp),
                strokeWidth = 6.dp,
                trackColor = KcalTheme.colors.ringTrack
            )
            Text("✨", fontSize = 34.sp, modifier = Modifier.scale(scale))
        }
        Spacer(Modifier.height(20.dp))
        Text(label.ifBlank { "Analyse en cours…" }, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "L'IA estime les calories et les macros de ton repas",
            style = MaterialTheme.typography.bodyMedium,
            color = KcalTheme.colors.muted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .clip(RoundedCornerShape(4.dp)),
            trackColor = KcalTheme.colors.ringTrack
        )
    }
}

@Composable
private fun ErrorCard(
    message: String,
    showSettings: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (showSettings) {
                TextButton(onClick = onOpenSettings) { Text("Réglages") }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Masquer l'erreur")
            }
        }
    }
}
