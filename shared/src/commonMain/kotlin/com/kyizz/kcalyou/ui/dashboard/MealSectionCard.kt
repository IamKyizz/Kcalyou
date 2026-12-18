package com.kyizz.kcalyou.ui.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kyizz.kcalyou.platform.photoModel
import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.ui.theme.KcalTheme

/**
 * Carte d'un moment de repas : total kcal, liste des repas (avec suppression) et bouton "+".
 * Un clic sur la carte ou sur "+" ouvre la modale d'ajout.
 */
@Composable
fun MealSectionCard(
    type: MealType,
    meals: List<MealEntity>,
    totalKcal: Int,
    onAdd: () -> Unit,
    onMealClick: (MealEntity) -> Unit,
    onDelete: (MealEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KcalTheme.colors

    KcalCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        onClick = onAdd,
        contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Text(type.emoji, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = when (meals.size) {
                        0 -> "Rien pour l'instant"
                        1 -> "1 élément"
                        else -> "${meals.size} éléments"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatKcal(totalKcal),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = " kcal",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            FilledIconButton(
                onClick = onAdd,
                shape = CircleShape,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Ajouter au ${type.label.lowercase()}")
            }
        }

        if (meals.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.cardBorder)
            meals.forEach { meal ->
                MealRow(meal = meal, onClick = { onMealClick(meal) }, onDelete = { onDelete(meal) })
            }
        }
    }
}

@Composable
private fun MealRow(meal: MealEntity, onClick: () -> Unit, onDelete: () -> Unit) {
    val colors = KcalTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = "Voir le détail", onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        val thumbShape = RoundedCornerShape(12.dp)
        if (meal.photoUri != null) {
            AsyncImage(
                model = photoModel(meal.photoUri),
                contentDescription = meal.nom,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(thumbShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(thumbShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Text("🍴", fontSize = 18.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = meal.nom,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "P ${meal.proteines} g · G ${meal.glucides} g · L ${meal.lipides} g",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted
            )
        }
        Text(
            text = "${meal.calories} kcal",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = "Supprimer ${meal.nom}",
                tint = colors.muted
            )
        }
    }
}
