package com.kyizz.kcalyou.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.ui.theme.KcalTheme

fun formatTime(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

/** "tous les jours", "en semaine", "le week-end" ou "L, M, J". */
fun formatDays(days: Int): String = when (days and ReminderEntity.ALL_DAYS) {
    ReminderEntity.ALL_DAYS -> "tous les jours"
    ReminderEntity.WEEKDAYS -> "en semaine"
    ReminderEntity.WEEKEND -> "le week-end"
    0 -> "aucun jour"
    else -> java.time.DayOfWeek.entries
        .filter { days and (1 shl (it.value - 1)) != 0 }
        .joinToString(", ") { com.kyizz.kcalyou.util.DateUtils.dayShortLabel(it) }
}

/** Résumé d'un rappel : "12:30 · tous les jours" ou "Heures selon les jours · 5 j/7". */
fun reminderSummary(reminder: ReminderEntity): String {
    if (!reminder.enabled) return "Pas de rappel"
    val active = reminder.weekTimes().filterNotNull()
    if (active.isEmpty()) return "Aucun jour choisi"
    return if (active.distinct().size == 1) {
        "${formatTime(active.first().hour, active.first().minute)} · ${formatDays(reminder.days)}"
    } else {
        "Heures selon les jours · ${active.size} j/7"
    }
}

/**
 * Rappel d'un repas : interrupteur, puis une pastille par jour (taille identique) indiquant son
 * heure. Toucher un jour permet de choisir son heure, de l'appliquer à d'autres jours ou de
 * retirer le rappel ce jour-là.
 */
@Composable
fun ReminderRow(
    reminder: ReminderEntity,
    onChange: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingDay by remember { mutableStateOf<java.time.DayOfWeek?>(null) }
    var editAll by remember { mutableStateOf(false) }
    val type = reminder.mealType
    val colors = KcalTheme.colors

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Text(type.emoji, fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(reminderSummary(reminder), style = MaterialTheme.typography.labelMedium, color = colors.muted)
            }
            Switch(
                checked = reminder.enabled,
                onCheckedChange = { checked ->
                    // Réactivé sans aucun jour : on repart sur tous les jours à l'heure habituelle.
                    val base = if (checked && reminder.weekTimes().all { it == null }) {
                        reminder.withTimes(java.time.DayOfWeek.entries, reminder.mainTime())
                    } else {
                        reminder
                    }
                    onChange(base.copy(enabled = checked))
                }
            )
        }

        androidx.compose.animation.AnimatedVisibility(visible = reminder.enabled) {
            Column(Modifier.padding(top = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    java.time.DayOfWeek.entries.forEach { day ->
                        val time = reminder.timeOn(day)
                        val active = time != null
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(onClickLabel = "Heure du ${com.kyizz.kcalyou.util.DateUtils.dayShortLabel(day)}") { editingDay = day }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                com.kyizz.kcalyou.util.DateUtils.dayLetter(day),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else colors.muted
                            )
                            Text(
                                time?.let { formatTime(it.hour, it.minute) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else colors.muted
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Touche un jour pour régler son heure",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { editAll = true }) { Text("Même heure partout") }
                }
            }
        }
    }

    editingDay?.let { day ->
        DayTimeDialog(
            mealLabel = type.label,
            day = day,
            current = reminder.timeOn(day),
            fallback = reminder.mainTime(),
            onDismiss = { editingDay = null },
            onApply = { targets, time ->
                editingDay = null
                onChange(reminder.withTimes(targets, time).copy(enabled = true))
            },
            onRemove = {
                editingDay = null
                onChange(reminder.withTime(day, null))
            }
        )
    }

    if (editAll) {
        val main = reminder.mainTime()
        TimePickerDialog(
            title = "${type.label} · tous les jours",
            initialHour = main.hour,
            initialMinute = main.minute,
            onDismiss = { editAll = false },
            onConfirm = { h, m ->
                editAll = false
                onChange(reminder.withTimes(java.time.DayOfWeek.entries, java.time.LocalTime.of(h, m)).copy(enabled = true))
            }
        )
    }
}

private enum class ApplyScope(val label: String) {
    CE_JOUR("Ce jour"),
    SEMAINE("Lun→ven"),
    WEEKEND("Week-end"),
    TOUS("Tous")
}

/** Choix de l'heure d'un jour, avec possibilité de l'appliquer à d'autres jours. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayTimeDialog(
    mealLabel: String,
    day: java.time.DayOfWeek,
    current: java.time.LocalTime?,
    fallback: java.time.LocalTime,
    onDismiss: () -> Unit,
    onApply: (List<java.time.DayOfWeek>, java.time.LocalTime) -> Unit,
    onRemove: () -> Unit
) {
    val start = current ?: fallback
    val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    var scope by remember { mutableStateOf(ApplyScope.CE_JOUR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$mealLabel · ${com.kyizz.kcalyou.util.DateUtils.dayFullLabel(day)}") },
        text = {
            Column {
                TimePicker(state = state, colors = TimePickerDefaults.colors(selectorColor = MaterialTheme.colorScheme.primary))
                Text("Appliquer à", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    ApplyScope.entries.forEach { s ->
                        FilterChip(
                            selected = scope == s,
                            onClick = { scope = s },
                            label = { Text(s.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KcalTheme.colors.selectedContainer),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val targets = when (scope) {
                    ApplyScope.CE_JOUR -> listOf(day)
                    ApplyScope.SEMAINE -> java.time.DayOfWeek.entries.take(5)
                    ApplyScope.WEEKEND -> java.time.DayOfWeek.entries.takeLast(2)
                    ApplyScope.TOUS -> java.time.DayOfWeek.entries
                }
                onApply(targets, java.time.LocalTime.of(state.hour, state.minute))
            }) { Text("Valider") }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = onRemove) { Text("Retirer ce jour", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Annuler") }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    selectorColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

/**
 * Demande la permission de notification (Android 13+) si nécessaire, puis appelle [onResult]
 * avec true si les notifications sont autorisées.
 */
@Composable
fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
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