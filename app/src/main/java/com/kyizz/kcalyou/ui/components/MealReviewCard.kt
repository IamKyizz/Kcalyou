package com.kyizz.kcalyou.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.ui.MealReview
import com.kyizz.kcalyou.ui.theme.KcalTheme
import kotlin.math.abs

/**
 * Résultat d'un repas (nom, calories, macros). Un seul bouton crayon passe TOUS les champs en
 * édition en même temps ; la coche termine l'édition.
 */
@Composable
fun MealReviewCard(
    review: MealReview,
    editing: Boolean,
    onChange: (MealReview) -> Unit,
    onToggleEdit: () -> Unit,
    onRecomputeCalories: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KcalTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (editing) "Modifie les valeurs" else "Résultat de l'analyse",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted
                )
                if (!editing) {
                    Text(review.nom, style = MaterialTheme.typography.titleLarge)
                }
            }
            FilledTonalIconButton(onClick = onToggleEdit) {
                Icon(
                    if (editing) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = if (editing) "Terminer la modification" else "Modifier le nom, les calories et les macros"
                )
            }
        }

        AnimatedContent(
            targetState = editing,
            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
            label = "reviewEdit"
        ) { isEditing ->
            if (!isEditing) {
                Column {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            review.calories,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black)
                        )
                        Text(" kcal", style = MaterialTheme.typography.titleMedium, color = colors.muted, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MacroChip("🍗", "Prot.", review.proteines, Modifier.weight(1f))
                        MacroChip("🍞", "Gluc.", review.glucides, Modifier.weight(1f))
                        MacroChip("🥑", "Lip.", review.lipides, Modifier.weight(1f))
                    }
                    if (review.portions != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Portions estimées : ${review.portions}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                }
            } else {
                Column {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = review.nom,
                        onValueChange = { onChange(review.copy(nom = it.take(60))) },
                        label = { Text("Nom du repas") },
                        singleLine = true,
                        isError = review.nom.isBlank(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.cardBackground,
                            unfocusedContainerColor = colors.cardBackground
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    UnitTextField(
                        value = review.calories,
                        onValueChange = { onChange(review.copy(calories = it)) },
                        label = "Calories",
                        unit = "kcal",
                        allowDecimal = false,
                        isError = review.calories.toIntOrNull()?.let { it in 1..10_000 } != true,
                        errorText = "Entre 1 et 10 000"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UnitTextField(review.proteines, { onChange(review.copy(proteines = it)) }, "Prot.", "g",
                            Modifier.weight(1f), allowDecimal = false, isError = review.proteines.toIntOrNull() == null)
                        UnitTextField(review.glucides, { onChange(review.copy(glucides = it)) }, "Gluc.", "g",
                            Modifier.weight(1f), allowDecimal = false, isError = review.glucides.toIntOrNull() == null)
                        UnitTextField(review.lipides, { onChange(review.copy(lipides = it)) }, "Lip.", "g",
                            Modifier.weight(1f), allowDecimal = false, isError = review.lipides.toIntOrNull() == null)
                    }
                    val fromMacros = review.macrosKcal()
                    val kcal = review.calories.toIntOrNull()
                    if (kcal != null && abs(fromMacros - kcal) > 25) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Les macros représentent $fromMacros kcal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRecomputeCalories) { Text("Utiliser") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroChip(emoji: String, label: String, grams: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(KcalTheme.colors.cardBackground)
            .padding(vertical = 8.dp)
    ) {
        Text(emoji)
        Text("$grams g", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
        Text(label, style = MaterialTheme.typography.labelSmall, color = KcalTheme.colors.muted)
    }
}
