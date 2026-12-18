package com.kyizz.kcalyou.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.data.local.BodyMeasurementEntity
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.UserEntity
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.components.UnitTextField
import com.kyizz.kcalyou.ui.components.parseDecimal
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.util.DateUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
private val FullDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

private fun fmt1(value: Double): String = "%.1f".format(Locale.FRENCH, value).removeSuffix(",0")
private fun signed(value: Double, unit: String): String =
    (if (value > 0) "+" else if (value < 0) "−" else "±") + fmt1(abs(value)) + " " + unit

private enum class Period(val label: String, val days: Long?) {
    MOIS("1 mois", 31), TRIMESTRE("3 mois", 92), ANNEE("1 an", 366), TOUT("Tout", null)
}

/**
 * Suivi de progression : poids (courbe), IMC, taille et composition corporelle, historique.
 * Chaque nouvelle mesure met à jour le profil et recalcule les objectifs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    user: UserEntity,
    measurements: List<BodyMeasurementEntity>,
    onBack: () -> Unit,
    onAddMeasurement: (poids: Double, taille: Int, fat: Double?, muscle: Double?, eau: Double?) -> Unit,
    onDeleteMeasurement: (BodyMeasurementEntity) -> Unit
) {
    val colors = KcalTheme.colors
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<BodyMeasurementEntity?>(null) }
    var period by rememberSaveable { mutableStateOf(Period.TRIMESTRE) }

    val latest = measurements.lastOrNull()
    val first = measurements.firstOrNull()

    Scaffold(
        containerColor = colors.screenBackground,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text("Progression", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddSheet = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Nouvelle mesure")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.screenBackground)
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // ---- Résumé : poids actuel, évolution, IMC
            item(key = "summary") {
                val poids = latest?.poidsKg ?: user.poidsKg
                val taille = latest?.tailleCm ?: user.tailleCm
                val delta = if (first != null && latest != null && first.id != latest.id) latest.poidsKg - first.poidsKg else null
                val imc = NutritionCalculator.imc(poids, taille)
                val goodDirection = delta != null && when (user.objectif) {
                    Objectif.PERTE -> delta < 0
                    Objectif.PRISE -> delta > 0
                    Objectif.MAINTIEN -> abs(delta) <= 1.0
                }
                KcalCard {
                    Text("Poids actuel", style = MaterialTheme.typography.labelLarge, color = colors.muted)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(fmt1(poids), style = MaterialTheme.typography.displayMedium)
                        Text(" kg", style = MaterialTheme.typography.titleMedium, color = colors.muted, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    if (delta != null && first != null) {
                        Text(
                            text = "${signed(delta, "kg")} depuis le ${DateUtils.fromStorage(first.dateJour).format(ShortDate)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (goodDirection) colors.ringGreen else colors.ringAmber
                        )
                    } else {
                        Text(
                            "Ajoute des mesures régulièrement pour suivre ton évolution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = colors.cardBorder)
                    Spacer(Modifier.height(12.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text("IMC", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                            Text(fmt1(imc), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                            Text(NutritionCalculator.imcCategorie(imc), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Objectif", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                            Text(user.objectif.emoji, style = MaterialTheme.typography.titleLarge)
                            Text(user.objectif.label, style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { showAddSheet = true },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Nouvelle mesure")
                    }
                }
            }

            // ---- Courbe de poids
            item(key = "chart") {
                val today = LocalDate.now()
                val points = measurements.filter { m ->
                    val days = period.days ?: return@filter true
                    !DateUtils.fromStorage(m.dateJour).isBefore(today.minusDays(days))
                }
                KcalCard(contentPadding = PaddingValues(16.dp)) {
                    Text("Évolution du poids", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(Period.entries) { p ->
                            FilterChip(
                                selected = period == p,
                                onClick = { period = p },
                                label = { Text(p.label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.selectedContainer)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (points.size >= 2) {
                        WeightChart(points)
                        Spacer(Modifier.height(6.dp))
                        Row {
                            Text(DateUtils.fromStorage(points.first().dateJour).format(ShortDate), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                            Spacer(Modifier.weight(1f))
                            Text(DateUtils.fromStorage(points.last().dateJour).format(ShortDate), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Text(
                                "Ajoute au moins 2 mesures sur cette période pour voir ta courbe 📈",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }

            // ---- Composition corporelle
            item(key = "composition") {
                KcalCard(contentPadding = PaddingValues(16.dp)) {
                    Text("Taille et composition", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile("📏", "Taille", "${latest?.tailleCm ?: user.tailleCm} cm", null, Modifier.weight(1f))
                        MetricTile("🧈", "Masse grasse", latestValue(measurements) { it.masseGrassePct }, "%", Modifier.weight(1f),
                            delta = deltaOf(measurements) { it.masseGrassePct }, lowerIsBetter = true)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile("💪", "Masse musculaire", latestValue(measurements) { it.masseMusculaireKg }, "kg", Modifier.weight(1f),
                            delta = deltaOf(measurements) { it.masseMusculaireKg }, lowerIsBetter = false)
                        MetricTile("💧", "Eau", latestValue(measurements) { it.eauPct }, "%", Modifier.weight(1f))
                    }
                }
            }

            // ---- Historique
            item(key = "historyTitle") {
                Text(
                    "Historique",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
            if (measurements.isEmpty()) {
                item(key = "empty") {
                    Text("Aucune mesure pour l'instant.", color = colors.muted, modifier = Modifier.padding(start = 4.dp))
                }
            }
            items(measurements.reversed(), key = { it.id }) { m ->
                KcalCard(contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                DateUtils.fromStorage(m.dateJour).format(FullDate),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted
                            )
                            Text("${fmt1(m.poidsKg)} kg · ${m.tailleCm} cm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val extras = listOfNotNull(
                                m.masseGrassePct?.let { "MG ${fmt1(it)} %" },
                                m.masseMusculaireKg?.let { "Muscle ${fmt1(it)} kg" },
                                m.eauPct?.let { "Eau ${fmt1(it)} %" }
                            )
                            if (extras.isNotEmpty()) {
                                Text(extras.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                            }
                        }
                        IconButton(onClick = { toDelete = m }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Supprimer la mesure", tint = colors.muted)
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            modifier = Modifier.statusBarsPadding(),
            containerColor = colors.cardBackground,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            AddMeasurementContent(
                latest = latest,
                user = user,
                onSave = { p, t, f, mu, e ->
                    onAddMeasurement(p, t, f, mu, e)
                    showAddSheet = false
                }
            )
        }
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Supprimer cette mesure ?") },
            text = { Text("Mesure du ${DateUtils.fromStorage(m.dateJour).format(FullDate)} (${fmt1(m.poidsKg)} kg).") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteMeasurement(m)
                    toDelete = null
                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Annuler") } }
        )
    }
}

private fun latestValue(list: List<BodyMeasurementEntity>, selector: (BodyMeasurementEntity) -> Double?): String =
    list.lastOrNull { selector(it) != null }?.let { fmt1(selector(it)!!) } ?: "—"

/** Écart entre les deux dernières mesures renseignant cette valeur. */
private fun deltaOf(list: List<BodyMeasurementEntity>, selector: (BodyMeasurementEntity) -> Double?): Double? {
    val values = list.mapNotNull(selector)
    return if (values.size >= 2) values.last() - values[values.size - 2] else null
}

@Composable
private fun MetricTile(
    emoji: String,
    label: String,
    value: String,
    unit: String?,
    modifier: Modifier = Modifier,
    delta: Double? = null,
    lowerIsBetter: Boolean? = null
) {
    val colors = KcalTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(12.dp)
    ) {
        Text("$emoji  $label", style = MaterialTheme.typography.labelMedium, color = colors.muted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            if (unit != null && value != "—") {
                Text(" $unit", style = MaterialTheme.typography.labelMedium, color = colors.muted, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        if (delta != null && unit != null) {
            val good = when (lowerIsBetter) {
                true -> delta < 0
                false -> delta > 0
                null -> true
            }
            Text(
                signed(delta, unit),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (delta == 0.0) colors.muted else if (good) colors.ringGreen else colors.ringAmber
            )
        }
    }
}

/** Courbe du poids : ligne lissée, aire dégradée et points de mesure. */
@Composable
private fun WeightChart(points: List<BodyMeasurementEntity>) {
    val colors = KcalTheme.colors
    val line = MaterialTheme.colorScheme.primary
    val minW = points.minOf { it.poidsKg }
    val maxW = points.maxOf { it.poidsKg }
    val padding = ((maxW - minW) * 0.15).coerceAtLeast(0.5)
    val low = minW - padding
    val high = maxW + padding
    val firstDay = DateUtils.fromStorage(points.first().dateJour).toEpochDay()
    val lastDay = DateUtils.fromStorage(points.last().dateJour).toEpochDay()
    val span = (lastDay - firstDay).coerceAtLeast(1)

    Row {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .height(160.dp)
                .padding(end = 8.dp)
        ) {
            Text(fmt1(maxW), style = MaterialTheme.typography.labelSmall, color = colors.muted)
            Text(fmt1(minW), style = MaterialTheme.typography.labelSmall, color = colors.muted)
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(160.dp)
        ) {
            val w = size.width
            val h = size.height
            fun x(m: BodyMeasurementEntity): Float {
                val d = DateUtils.fromStorage(m.dateJour).toEpochDay() - firstDay
                return if (points.size == 1) w / 2 else (d.toFloat() / span) * w
            }
            fun y(m: BodyMeasurementEntity): Float = (h - ((m.poidsKg - low) / (high - low) * h)).toFloat()

            // Lignes de repère
            for (i in 0..3) {
                val gy = h * i / 3f
                drawLine(colors.ringTrack, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx())
            }

            val path = Path()
            points.forEachIndexed { i, m ->
                if (i == 0) path.moveTo(x(m), y(m)) else path.lineTo(x(m), y(m))
            }
            val area = Path().apply {
                addPath(path)
                lineTo(x(points.last()), h)
                lineTo(x(points.first()), h)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.28f), line.copy(alpha = 0f))))
            drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            points.forEach { m ->
                drawCircle(colors.cardBackground, radius = 5.dp.toPx(), center = Offset(x(m), y(m)))
                drawCircle(line, radius = 3.5.dp.toPx(), center = Offset(x(m), y(m)))
            }
        }
    }
}

/** Formulaire de nouvelle mesure (poids obligatoire, le reste facultatif). */
@Composable
private fun AddMeasurementContent(
    latest: BodyMeasurementEntity?,
    user: UserEntity,
    onSave: (Double, Int, Double?, Double?, Double?) -> Unit
) {
    var poidsText by rememberSaveable { mutableStateOf(fmt1(latest?.poidsKg ?: user.poidsKg)) }
    var tailleText by rememberSaveable { mutableStateOf((latest?.tailleCm ?: user.tailleCm).toString()) }
    var fatText by rememberSaveable { mutableStateOf("") }
    var muscleText by rememberSaveable { mutableStateOf("") }
    var waterText by rememberSaveable { mutableStateOf("") }

    val poids = parseDecimal(poidsText)
    val taille = tailleText.toIntOrNull()
    val fat = fatText.takeIf { it.isNotBlank() }?.let(::parseDecimal)
    val muscle = muscleText.takeIf { it.isNotBlank() }?.let(::parseDecimal)
    val water = waterText.takeIf { it.isNotBlank() }?.let(::parseDecimal)

    val poidsOk = poids != null && poids in NutritionCalculator.POIDS_RANGE
    val tailleOk = taille != null && taille in NutritionCalculator.TAILLE_RANGE
    val fatOk = fatText.isBlank() || (fat != null && fat in NutritionCalculator.MASSE_GRASSE_RANGE)
    val muscleOk = muscleText.isBlank() || (muscle != null && muscle > 5 && muscle < (poids ?: 300.0))
    val waterOk = waterText.isBlank() || (water != null && water in NutritionCalculator.EAU_RANGE)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Text("Nouvelle mesure", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Tes objectifs seront recalculés avec ces valeurs.",
            style = MaterialTheme.typography.bodySmall,
            color = KcalTheme.colors.muted
        )
        Spacer(Modifier.height(16.dp))
        UnitTextField(poidsText, { poidsText = it }, "Poids", "kg", isError = poidsText.isNotBlank() && !poidsOk, errorText = "Entre 30 et 300 kg")
        Spacer(Modifier.height(10.dp))
        UnitTextField(tailleText, { tailleText = it }, "Taille", "cm", isError = tailleText.isNotBlank() && !tailleOk, errorText = "Entre 120 et 230 cm", allowDecimal = false)
        Spacer(Modifier.height(16.dp))
        Text("Composition corporelle (facultatif)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        UnitTextField(fatText, { fatText = it }, "Masse grasse", "%", isError = !fatOk, errorText = "Entre 3 et 70 %",
            placeholder = latest?.masseGrassePct?.let { "Dernière : ${fmt1(it)}" })
        Spacer(Modifier.height(10.dp))
        UnitTextField(muscleText, { muscleText = it }, "Masse musculaire", "kg", isError = !muscleOk, errorText = "Inférieure au poids",
            placeholder = latest?.masseMusculaireKg?.let { "Dernière : ${fmt1(it)}" })
        Spacer(Modifier.height(10.dp))
        UnitTextField(waterText, { waterText = it }, "Eau corporelle", "%", isError = !waterOk, errorText = "Entre 30 et 80 %",
            placeholder = latest?.eauPct?.let { "Dernière : ${fmt1(it)}" })
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { onSave(poids!!, taille!!, fat, muscle, water) },
            enabled = poidsOk && tailleOk && fatOk && muscleOk && waterOk,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Enregistrer la mesure", style = MaterialTheme.typography.titleMedium)
        }
    }
}
