package com.kyizz.kcalyou.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.data.local.ActivityEntity
import com.kyizz.kcalyou.data.local.CaloriesSource
import com.kyizz.kcalyou.data.local.Intensite
import com.kyizz.kcalyou.data.local.SportType
import com.kyizz.kcalyou.ui.ActivityFormState
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.ui.theme.KcalTheme

/** Carte "Activité physique" du jour : total dépensé, liste, bouton "+". */
@Composable
fun ActivitySectionCard(
    activities: List<ActivityEntity>,
    totalKcal: Int,
    bonusKcal: Int,
    bonusEnabled: Boolean,
    onAdd: () -> Unit,
    onActivityClick: (ActivityEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KcalTheme.colors
    KcalCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onAdd,
        contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colors.bonus.copy(alpha = 0.16f))
            ) {
                Text("🏃", fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Activité physique", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = when {
                        activities.isEmpty() -> "Du sport aujourd'hui ?"
                        bonusEnabled && bonusKcal > 0 -> "+${formatKcal(bonusKcal)} kcal ajoutées à ton objectif"
                        bonusEnabled -> "Déjà compris dans ton objectif"
                        else -> "${activities.size} activité${if (activities.size > 1) "s" else ""}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (activities.isNotEmpty() && bonusEnabled) colors.bonus else colors.muted
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatKcal(totalKcal),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = if (totalKcal > 0) colors.bonus else MaterialTheme.colorScheme.onSurface
                )
                Text(" kcal", style = MaterialTheme.typography.labelMedium, color = colors.muted, modifier = Modifier.padding(bottom = 3.dp))
            }
            Spacer(Modifier.width(10.dp))
            FilledIconButton(onClick = onAdd, shape = CircleShape, modifier = Modifier.size(42.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "Ajouter une activité physique")
            }
        }
        if (activities.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.cardBorder)
            activities.forEach { activity ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "Modifier l'activité") { onActivityClick(activity) }
                        .padding(vertical = 6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) { Text(activity.sport.emoji, fontSize = 18.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(activity.nom, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${activity.dureeMin} min · ${activity.intensite.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted
                        )
                    }
                    Text(
                        "−${activity.calories} kcal",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.bonus
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
    }
}

/** Actions de la modale d'activité (câblées au ViewModel). */
data class ActivityActions(
    val onSport: (SportType) -> Unit,
    val onDescription: (String) -> Unit,
    val onDuration: (Int) -> Unit,
    val onIntensity: (Intensite) -> Unit,
    val onCalories: (String) -> Unit,
    val onEstimate: () -> Unit,
    val onManualEntry: () -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onClose: () -> Unit
)

/**
 * Ajout / modification d'une activité : sport (liste ou description libre), durée, intensité,
 * estimation des calories par l'IA, valeur toujours modifiable.
 */
@Composable
fun ActivitySheetContent(state: ActivityFormState, actions: ActivityActions) {
    val colors = KcalTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.editingId != null) "Modifier l'activité" else "Activité physique",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted
                )
                Text(
                    state.sport?.let { "${it.emoji}  ${it.label}" } ?: "Qu'as-tu fait ?",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            IconButton(onClick = actions.onClose) { Icon(Icons.Rounded.Close, contentDescription = "Fermer") }
        }

        // ---- Sport
        Spacer(Modifier.height(12.dp))
        Text("Type d'activité", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        SportGrid(selected = state.sport, onSelect = actions.onSport)

        // ---- Description (obligatoire pour "Autre", facultative sinon)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.description,
            onValueChange = actions.onDescription,
            label = { Text(if (state.sport == SportType.AUTRE) "Décris ton activité" else "Précisions (facultatif)") },
            placeholder = {
                Text(
                    if (state.sport == SportType.AUTRE) "Ex. : jardinage intensif, déménagement, ski de fond…"
                    else "Ex. : fractionné 10 × 400 m, côtes, 25 km/h…"
                )
            },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // ---- Durée
        Spacer(Modifier.height(14.dp))
        Text("Durée", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { actions.onDuration(state.dureeMin - 5) }, enabled = state.dureeMin > 5) {
                Icon(Icons.Rounded.Remove, contentDescription = "Moins 5 minutes")
            }
            Text(
                formatDuration(state.dureeMin),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            FilledTonalIconButton(onClick = { actions.onDuration(state.dureeMin + 5) }, enabled = state.dureeMin < 600) {
                Icon(Icons.Rounded.Add, contentDescription = "Plus 5 minutes")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(15, 30, 45, 60, 90, 120)) { minutes ->
                FilterChip(
                    selected = state.dureeMin == minutes,
                    onClick = { actions.onDuration(minutes) },
                    label = { Text(formatDuration(minutes)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.selectedContainer)
                )
            }
        }

        // ---- Intensité
        Spacer(Modifier.height(14.dp))
        Text("Intensité de l'effort", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Intensite.entries.forEach { level ->
                val selected = state.intensite == level
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) colors.selectedContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else colors.cardBorder,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { actions.onIntensity(level) }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                ) {
                    Text(
                        when (level) {
                            Intensite.LEGERE -> "🙂"
                            Intensite.MODEREE -> "😅"
                            Intensite.INTENSE -> "🥵"
                        },
                        fontSize = 20.sp
                    )
                    Text(level.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            state.intensite.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            modifier = Modifier.padding(top = 4.dp)
        )

        // ---- Calories
        Spacer(Modifier.height(16.dp))
        if (state.showCaloriesField) {
            Text("Calories dépensées", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = state.caloriesText,
                onValueChange = actions.onCalories,
                singleLine = true,
                suffix = { Text("kcal") },
                isError = state.caloriesText.isNotEmpty() && state.calories == null,
                supportingText = {
                    Text(
                        when (state.source) {
                            CaloriesSource.IA -> "✨ ${CaloriesSource.IA.label} · modifiable"
                            CaloriesSource.MET -> "${CaloriesSource.MET.label} · modifiable"
                            CaloriesSource.MANUEL -> if (state.estimatedCalories != null) {
                                "Corrigé par toi (estimation : ${state.estimatedCalories} kcal)"
                            } else {
                                CaloriesSource.MANUEL.label
                            }
                            null -> "Saisis les calories dépensées"
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black, color = colors.bonus),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedVisibility(visible = state.infoMessage != null) {
            Text(
                state.infoMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.ringAmber,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        AnimatedVisibility(visible = state.errorMessage != null) {
            Text(
                state.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(Modifier.height(16.dp))
        // ---- Actions
        if (!state.showCaloriesField) {
            Button(
                onClick = actions.onEstimate,
                enabled = state.canEstimate,
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isEstimating) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text("Estimation en cours…", style = MaterialTheme.typography.titleMedium)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Estimer les calories", style = MaterialTheme.typography.titleMedium)
                }
            }
            TextButton(
                onClick = actions.onManualEntry,
                enabled = state.sport != null && !state.isEstimating,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) { Text("Je connais mes calories, les saisir moi-même") }
            if (state.sport == SportType.AUTRE && state.description.isBlank()) {
                Text(
                    "Décris ton activité pour que l'IA puisse l'estimer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = actions.onEstimate,
                    enabled = state.canEstimate,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isEstimating) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.estimatedCalories != null) "Ré-estimer" else "Estimer")
                    }
                }
                Button(
                    onClick = actions.onSave,
                    enabled = state.canSave,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(1.4f)
                ) { Text("Enregistrer", style = MaterialTheme.typography.titleSmall) }
            }
        }

        if (state.editingId != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = actions.onDelete,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Supprimer cette activité", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SportGrid(selected: SportType?, onSelect: (SportType) -> Unit) {
    val colors = KcalTheme.colors
    // Grille de 3 colonnes (sans LazyGrid : contenu court, dans une colonne défilante).
    SportType.entries.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { sport ->
                val isSelected = sport == selected
                Surface(
                    onClick = { onSelect(sport) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) colors.selectedContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else colors.cardBorder
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        Text(sport.emoji, fontSize = 22.sp)
                        Text(
                            sport.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun formatDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${"%02d".format(minutes % 60)}"
}
