package com.kyizz.kcalyou.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.ui.DaySummary
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.util.DateUtils
import kotlinx.datetime.LocalDate

/**
 * Récapitulatif de la semaine : 7 mini-anneaux cliquables (L M M J V S D).
 * Un clic affiche l'historique du jour sur le Dashboard.
 */
@Composable
fun WeekCard(
    week: List<DaySummary>,
    weekLabel: String,
    canGoToNextWeek: Boolean,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentWeek = week.any { it.isToday }
    val successDays = week.count { !it.isFuture && it.hasMeals && it.progress >= RingThresholds.LOW && it.progress <= 1f }

    KcalCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCurrentWeek) "Cette semaine" else "Semaine",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$weekLabel · $successDays jour${if (successDays > 1) "s" else ""} réussi${if (successDays > 1) "s" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = KcalTheme.colors.muted
                )
            }
            IconButton(onClick = onPreviousWeek) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Semaine précédente")
            }
            IconButton(onClick = onNextWeek, enabled = canGoToNextWeek) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Semaine suivante")
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            week.forEachIndexed { index, day ->
                DayRing(
                    day = day,
                    animationDelayMs = index * 60,
                    onClick = { onSelectDay(day.date) }
                )
            }
        }
    }
}

@Composable
private fun DayRing(
    day: DaySummary,
    animationDelayMs: Int,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val background by animateColorAsState(
        targetValue = if (day.isSelected) primary.copy(alpha = 0.12f) else Color.Transparent,
        label = "daySelection"
    )
    val description = buildString {
        append(DateUtils.fullLabel(day.date))
        if (day.hasMeals) append(", ${day.calories} kcal") else append(", aucun repas")
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(enabled = !day.isFuture, onClick = onClick)
            .semantics { contentDescription = description }
            .alpha(if (day.isFuture) 0.35f else 1f)
            .padding(horizontal = 5.dp, vertical = 8.dp)
    ) {
        Text(
            text = day.letter,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (day.isToday || day.isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (day.isToday) primary else KcalTheme.colors.muted
        )
        Spacer(Modifier.height(6.dp))
        AnimatedRing(
            progress = day.progress,
            size = 32.dp,
            strokeWidth = 4.5.dp,
            color = calorieRingColor(day.progress, KcalTheme.colors),
            animationDelayMs = animationDelayMs
        ) {
            Text(
                text = day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (day.isToday) primary else Color.Transparent)
        )
    }
}
