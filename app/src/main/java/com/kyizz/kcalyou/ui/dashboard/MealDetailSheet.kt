package com.kyizz.kcalyou.ui.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.kyizz.kcalyou.ui.MainViewModel
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditOff
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.kyizz.kcalyou.ui.MealReview
import com.kyizz.kcalyou.ui.components.MealReviewCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.UserEntity
import com.kyizz.kcalyou.ui.components.AnimatedRing
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.util.DateUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Fiche détaillée d'un repas : photo, calories, part de l'objectif, macros (grammes, % de la
 * cible, répartition énergétique), changement de moment et suppression.
 */
@Composable
fun MealDetailContent(
    meal: MealEntity,
    user: UserEntity,
    onMove: (MealType) -> Unit,
    onSaveValues: (MealReview) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val colors = KcalTheme.colors
    var editing by remember(meal.id) { mutableStateOf(false) }
    var draftReview by remember(meal) { mutableStateOf(MealReview.from(meal)) }
    val addedAt = Instant.ofEpochMilli(meal.timestamp).atZone(ZoneId.systemDefault())
    val dayLabel = DateUtils.fullLabel(DateUtils.fromStorage(meal.dateJour))
    val shareOfDay = if (user.caloriesCibles > 0) meal.calories.toFloat() / user.caloriesCibles else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        // En-tête
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${meal.momentRepas.emoji}  ${meal.momentRepas.label} · ${addedAt.format(TimeFormat)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted
                )
                Spacer(Modifier.height(2.dp))
                Text(text = meal.nom, style = MaterialTheme.typography.headlineSmall)
                Text(text = dayLabel, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            IconButton(onClick = {
                draftReview = MealReview.from(meal)
                editing = !editing
            }) {
                Icon(
                    if (editing) Icons.Rounded.EditOff else Icons.Rounded.Edit,
                    contentDescription = if (editing) "Annuler la modification" else "Modifier le nom, les calories et les macros"
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Fermer")
            }
        }

        if (editing) {
            Spacer(Modifier.height(12.dp))
            MealReviewCard(
                review = draftReview,
                editing = true,
                onChange = { draftReview = it },
                onToggleEdit = {
                    if (draftReview.isValid()) {
                        onSaveValues(draftReview)
                        editing = false
                    }
                },
                onRecomputeCalories = { draftReview = draftReview.copy(calories = draftReview.macrosKcal().toString()) }
            )
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.Button(
                onClick = {
                    onSaveValues(draftReview)
                    editing = false
                },
                enabled = draftReview.isValid(),
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Enregistrer les modifications") }
            return@Column
        }

        Spacer(Modifier.height(16.dp))

        // Photo du repas (ou illustration)
        val photoShape = RoundedCornerShape(22.dp)
        if (meal.photoUri != null) {
            AsyncImage(
                model = Uri.parse(meal.photoUri),
                contentDescription = meal.nom,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(photoShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Spacer(Modifier.height(16.dp))
        }

        // Calories + part de l'objectif quotidien
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(16.dp)
        ) {
            AnimatedRing(progress = shareOfDay, size = 72.dp, strokeWidth = 8.dp, color = MaterialTheme.colorScheme.primary) {
                Text(if (meal.photoUri == null) meal.momentRepas.emoji else "🔥", fontSize = 24.sp)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatKcal(meal.calories),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black)
                    )
                    Text(
                        " kcal",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.muted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Text(
                    text = "${(shareOfDay * 100).roundToInt()} % de ton objectif quotidien",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Macros
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MacroDetailTile("🍗", "Protéines", meal.proteines, user.proteinesCibles, colors.protein, Modifier.weight(1f))
            MacroDetailTile("🍞", "Glucides", meal.glucides, user.glucidesCibles, colors.carbs, Modifier.weight(1f))
            MacroDetailTile("🥑", "Lipides", meal.lipides, user.lipidesCibles, colors.fat, Modifier.weight(1f))
        }

        Spacer(Modifier.height(14.dp))
        EnergySplitBar(meal)

        meal.prompt?.let { prompt ->
            Spacer(Modifier.height(20.dp))
            MealPromptCard(prompt)
        }

        Spacer(Modifier.height(20.dp))
        Text("Moment du repas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MealType.entries) { type ->
                FilterChip(
                    selected = meal.momentRepas == type,
                    onClick = { onMove(type) },
                    label = { Text("${type.emoji} ${type.label}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.selectedContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = meal.momentRepas == type,
                        borderColor = colors.cardBorder,
                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                        selectedBorderWidth = 1.5.dp
                    )
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = onDelete,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Supprimer ce repas", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun MacroDetailTile(
    emoji: String,
    label: String,
    grams: Int,
    target: Int,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val percent = if (target > 0) (grams * 100f / target).roundToInt() else 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = 12.dp, horizontal = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.18f))
        ) {
            Text(emoji, fontSize = 16.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text("$grams g", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        Text(label, style = MaterialTheme.typography.labelSmall, color = KcalTheme.colors.muted)
        Text(
            "$percent % de la cible",
            style = MaterialTheme.typography.labelSmall,
            color = KcalTheme.colors.muted,
            textAlign = TextAlign.Center
        )
    }
}

/** Texte écrit pour l'analyse du repas, avec un bouton pour le copier (gardé 7 jours). */
@Composable
private fun MealPromptCard(prompt: String) {
    val context = LocalContext.current
    var copied by remember(prompt) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000)
            copied = false
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Ce que tu as écrit",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("Repas", prompt))
                copied = true
            }) {
                Icon(
                    if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "Copié" else "Copier")
            }
        }
        Text(
            text = prompt,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = 8.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Les textes écrits sont supprimés au bout de ${MainViewModel.PROMPT_RETENTION_DAYS} jours pour ne pas prendre trop de place sur le téléphone.",
            style = MaterialTheme.typography.labelSmall,
            color = KcalTheme.colors.muted,
            modifier = Modifier.padding(end = 8.dp)
        )
    }
}

/** Barre de répartition énergétique : part des calories venant de chaque macro. */
@Composable
private fun EnergySplitBar(meal: MealEntity) {
    val colors = KcalTheme.colors
    val p = meal.proteines * 4f
    val g = meal.glucides * 4f
    val l = meal.lipides * 9f
    val total = p + g + l
    if (total <= 0f) return

    Text("Origine des calories", style = MaterialTheme.typography.labelLarge, color = colors.muted)
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        if (p > 0f) Box(Modifier.weight(p).fillMaxHeight().background(colors.protein))
        if (g > 0f) Box(Modifier.weight(g).fillMaxHeight().background(colors.carbs))
        if (l > 0f) Box(Modifier.weight(l).fillMaxHeight().background(colors.fat))
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LegendDot(colors.protein, "Prot. ${(p / total * 100).roundToInt()} %")
        LegendDot(colors.carbs, "Gluc. ${(g / total * 100).roundToInt()} %")
        LegendDot(colors.fat, "Lip. ${(l / total * 100).roundToInt()} %")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = KcalTheme.colors.muted)
    }
}
