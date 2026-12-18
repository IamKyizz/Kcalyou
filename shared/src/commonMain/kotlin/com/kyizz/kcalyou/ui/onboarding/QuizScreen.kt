package com.kyizz.kcalyou.ui.onboarding

import com.kyizz.kcalyou.platform.PlatformBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.ui.components.ReminderRow
import com.kyizz.kcalyou.ui.components.UnitTextField
import com.kyizz.kcalyou.platform.rememberNotificationPermissionRequester
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.ui.theme.KcalTheme
import kotlin.math.roundToInt

/** Réponses validées du quiz. */
data class QuizAnswers(
    val prenom: String,
    val age: Int,
    val poidsKg: Double,
    val tailleCm: Int,
    val sexe: Sexe,
    val activite: NiveauActivite,
    val objectif: Objectif,
    val masseGrassePct: Double? = null,
    val masseMusculaireKg: Double? = null,
    val eauPct: Double? = null,
    val reminders: List<ReminderEntity> = ReminderEntity.defaults()
)

private enum class QuizStep {
    BIENVENUE, PRENOM, SEXE, AGE, TAILLE, POIDS, COMPOSITION, ACTIVITE, OBJECTIF, RAPPELS, RECAP
}

// Rappels encodés en texte pour survivre aux recréations d'écran (rememberSaveable).
private fun encodeReminders(list: List<ReminderEntity>): String =
    list.joinToString(";") { "${it.mealType.name}|${it.enabled}|${it.hour}|${it.minute}|${it.days}|${it.schedule}" }

private fun decodeReminders(code: String): List<ReminderEntity> {
    val parsed = code.split(";").mapNotNull { item ->
        val p = item.split("|")
        val type = MealType.entries.firstOrNull { it.name == p.getOrNull(0) } ?: return@mapNotNull null
        ReminderEntity(
            type,
            p.getOrNull(1) == "true",
            p.getOrNull(2)?.toIntOrNull() ?: 12,
            p.getOrNull(3)?.toIntOrNull() ?: 0,
            p.getOrNull(4)?.toIntOrNull() ?: ReminderEntity.ALL_DAYS,
            p.getOrNull(5).orEmpty()
        )
    }
    return ReminderEntity.defaults().map { def -> parsed.firstOrNull { it.mealType == def.mealType } ?: def }
}

/** Valeur décimale facultative : null si vide, NaN si invalide. */
private fun parseOptional(text: String): Double? {
    if (text.isBlank()) return null
    return text.replace(',', '.').toDoubleOrNull() ?: Double.NaN
}

/**
 * Quiz d'onboarding : un écran par question, transitions fluides, validation en direct,
 * puis récapitulatif des besoins calculés (Mifflin-St Jeor) avant enregistrement.
 */
@Composable
fun QuizScreen(onFinish: (QuizAnswers) -> Unit) {
    val steps = QuizStep.entries
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var goingForward by remember { mutableStateOf(true) }
    var isSaving by rememberSaveable { mutableStateOf(false) }

    var prenom by rememberSaveable { mutableStateOf("") }
    var sexe by rememberSaveable { mutableStateOf<Sexe?>(null) }
    var ageText by rememberSaveable { mutableStateOf("") }
    var tailleText by rememberSaveable { mutableStateOf("") }
    var poidsText by rememberSaveable { mutableStateOf("") }
    var activite by rememberSaveable { mutableStateOf<NiveauActivite?>(null) }
    var objectif by rememberSaveable { mutableStateOf<Objectif?>(null) }
    var fatText by rememberSaveable { mutableStateOf("") }
    var muscleText by rememberSaveable { mutableStateOf("") }
    var waterText by rememberSaveable { mutableStateOf("") }
    // Par défaut : rappels proposés pour les 3 repas principaux (modifiables).
    var remindersCode by rememberSaveable {
        mutableStateOf(
            encodeReminders(ReminderEntity.defaults().map { it.copy(enabled = it.mealType != MealType.GOUTER) })
        )
    }
    var notificationsRefused by rememberSaveable { mutableStateOf(false) }
    val reminders = decodeReminders(remindersCode)

    val age = ageText.toIntOrNull()
    val taille = tailleText.toIntOrNull()
    val poids = poidsText.replace(',', '.').toDoubleOrNull()
    val fat = parseOptional(fatText)
    val muscle = parseOptional(muscleText)
    val water = parseOptional(waterText)
    val fatValid = fat == null || fat in NutritionCalculator.MASSE_GRASSE_RANGE
    val muscleValid = muscle == null || (muscle > 5.0 && muscle < (poids ?: 300.0))
    val waterValid = water == null || water in NutritionCalculator.EAU_RANGE
    val hasComposition = fat != null || muscle != null || water != null

    val requestNotifications = rememberNotificationPermissionRequester { granted ->
        if (!granted) {
            notificationsRefused = true
            remindersCode = encodeReminders(reminders.map { it.copy(enabled = false) })
        }
        goingForward = true
        stepIndex++
    }

    val step = steps[stepIndex]
    val canContinue = when (step) {
        QuizStep.BIENVENUE -> true
        QuizStep.PRENOM -> prenom.trim().length in 1..30
        QuizStep.SEXE -> sexe != null
        QuizStep.AGE -> age != null && age in NutritionCalculator.AGE_RANGE
        QuizStep.TAILLE -> taille != null && taille in NutritionCalculator.TAILLE_RANGE
        QuizStep.POIDS -> poids != null && poids in NutritionCalculator.POIDS_RANGE
        QuizStep.COMPOSITION -> fatValid && muscleValid && waterValid
        QuizStep.ACTIVITE -> activite != null
        QuizStep.OBJECTIF -> objectif != null
        QuizStep.RAPPELS -> true
        QuizStep.RECAP -> !isSaving
    }

    fun next() {
        if (!canContinue) return
        if (step == QuizStep.RECAP) {
            val s = sexe ?: return
            val a = activite ?: return
            val o = objectif ?: return
            isSaving = true
            onFinish(
                QuizAnswers(
                    prenom = prenom.trim(),
                    age = age ?: return,
                    poidsKg = poids ?: return,
                    tailleCm = taille ?: return,
                    sexe = s,
                    activite = a,
                    objectif = o,
                    masseGrassePct = fat,
                    masseMusculaireKg = muscle,
                    eauPct = water,
                    reminders = reminders
                )
            )
        } else if (step == QuizStep.RAPPELS && reminders.any { it.enabled }) {
            // Permission de notification demandée seulement si au moins un rappel est choisi.
            requestNotifications()
        } else {
            goingForward = true
            stepIndex++
        }
    }

    fun back() {
        if (stepIndex > 0 && !isSaving) {
            goingForward = false
            stepIndex--
        }
    }

    PlatformBackHandler(enabled = stepIndex > 0) { back() }

    val progress by animateFloatAsState(
        targetValue = stepIndex.toFloat() / (steps.size - 1),
        animationSpec = tween(400),
        label = "quizProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KcalTheme.colors.screenBackground)
            .systemBarsPadding()
            .imePadding()
    ) {
        // Barre supérieure : retour + progression
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp)
        ) {
            Box(Modifier.size(48.dp)) {
                if (stepIndex > 0 && !isSaving) {
                    IconButton(onClick = { back() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Question précédente")
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                trackColor = KcalTheme.colors.ringTrack,
                drawStopIndicator = {}
            )
            Spacer(Modifier.width(56.dp))
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (goingForward) 1 else -1
                (slideInHorizontally(tween(320)) { it * dir / 3 } + fadeIn(tween(320)))
                    .togetherWith(slideOutHorizontally(tween(320)) { -it * dir / 3 } + fadeOut(tween(200)))
            },
            modifier = Modifier.weight(1f),
            label = "quizStep"
        ) { current ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                when (current) {
                    QuizStep.BIENVENUE -> WelcomeStep()
                    QuizStep.PRENOM -> PrenomStep(prenom, { prenom = it.take(30) }, onDone = { next() })
                    QuizStep.SEXE -> {
                        StepHeader("Tu es…", "Le métabolisme de base diffère selon le sexe biologique.")
                        Sexe.entries.forEach { s ->
                            OptionCard(
                                emoji = s.emoji,
                                title = s.label,
                                selected = sexe == s,
                                onClick = { sexe = s }
                            )
                        }
                    }
                    QuizStep.AGE -> NumberStep(
                        title = "Quel âge as-tu ?",
                        subtitle = "Les besoins énergétiques diminuent avec l'âge.",
                        value = ageText,
                        onValueChange = { ageText = it },
                        unit = "ans",
                        range = NutritionCalculator.AGE_RANGE.first.toDouble()..NutritionCalculator.AGE_RANGE.last.toDouble(),
                        defaultValue = 25.0,
                        step = 1.0,
                        allowDecimal = false,
                        onDone = { next() }
                    )
                    QuizStep.TAILLE -> NumberStep(
                        title = "Quelle est ta taille ?",
                        subtitle = "En centimètres.",
                        value = tailleText,
                        onValueChange = { tailleText = it },
                        unit = "cm",
                        range = NutritionCalculator.TAILLE_RANGE.first.toDouble()..NutritionCalculator.TAILLE_RANGE.last.toDouble(),
                        defaultValue = 170.0,
                        step = 1.0,
                        allowDecimal = false,
                        onDone = { next() }
                    )
                    QuizStep.POIDS -> NumberStep(
                        title = "Quel est ton poids actuel ?",
                        subtitle = "En kilogrammes, une décimale possible.",
                        value = poidsText,
                        onValueChange = { poidsText = it },
                        unit = "kg",
                        range = NutritionCalculator.POIDS_RANGE,
                        defaultValue = 70.0,
                        step = 0.5,
                        allowDecimal = true,
                        onDone = { next() }
                    )
                    QuizStep.COMPOSITION -> CompositionStep(
                        fatText = fatText,
                        onFatChange = { fatText = it },
                        fatError = !fatValid,
                        muscleText = muscleText,
                        onMuscleChange = { muscleText = it },
                        muscleError = !muscleValid,
                        waterText = waterText,
                        onWaterChange = { waterText = it },
                        waterError = !waterValid
                    )
                    QuizStep.RAPPELS -> {
                        StepHeader(
                            "Des rappels pour tes repas ?",
                            "Une petite notification aux heures choisies pour ne pas oublier de noter. Modifiable à tout moment dans les réglages."
                        )
                        KcalCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                            reminders.forEach { reminder ->
                                ReminderRow(
                                    reminder = reminder,
                                    onChange = { updated ->
                                        notificationsRefused = false
                                        remindersCode = encodeReminders(
                                            reminders.map { if (it.mealType == updated.mealType) updated else it }
                                        )
                                    }
                                )
                            }
                        }
                        if (notificationsRefused) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Notifications refusées : les rappels sont désactivés. Tu pourras les réactiver dans les réglages.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    QuizStep.ACTIVITE -> {
                        StepHeader("Ton niveau d'activité", "Sport et activité physique au quotidien.")
                        NiveauActivite.entries.forEach { a ->
                            OptionCard(
                                emoji = a.emoji,
                                title = a.label,
                                description = a.description,
                                selected = activite == a,
                                onClick = { activite = a }
                            )
                        }
                    }
                    QuizStep.OBJECTIF -> {
                        StepHeader("Ton objectif", "On ajuste tes calories en conséquence.")
                        Objectif.entries.forEach { o ->
                            OptionCard(
                                emoji = o.emoji,
                                title = o.label,
                                description = o.description,
                                selected = objectif == o,
                                onClick = { objectif = o }
                            )
                        }
                    }
                    QuizStep.RECAP -> {
                        val s = sexe
                        val a = activite
                        val o = objectif
                        if (s != null && a != null && o != null && age != null && taille != null && poids != null) {
                            RecapStep(
                                prenom.trim(), age, poids, taille, s, a, o,
                                masseGrassePct = fat?.takeIf { fatValid },
                                remindersCount = reminders.count { it.enabled }
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = { next() },
            enabled = canContinue,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 18.dp),
            colors = ButtonDefaults.buttonColors(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    text = when (step) {
                        QuizStep.BIENVENUE -> "Commencer"
                        QuizStep.COMPOSITION -> if (hasComposition) "Continuer" else "Je ne la connais pas, passer"
                        QuizStep.RAPPELS -> if (reminders.any { it.enabled }) "Activer ces rappels" else "Continuer sans rappel"
                        QuizStep.RECAP -> "C'est parti 🚀"
                        else -> "Continuer"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

// ---------------------------------------------------------------------- Étapes

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Text(text = title, style = MaterialTheme.typography.headlineLarge)
    Spacer(Modifier.height(8.dp))
    Text(text = subtitle, style = MaterialTheme.typography.bodyLarge, color = KcalTheme.colors.muted)
    Spacer(Modifier.height(28.dp))
}

@Composable
private fun WelcomeStep() {
    Spacer(Modifier.height(32.dp))
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(132.dp)
            .clip(CircleShape)
            .background(KcalTheme.colors.selectedContainer)
    ) {
        com.kyizz.kcalyou.ui.mascot.PierrotMascot(
            mood = com.kyizz.kcalyou.ui.mascot.PierrotMood.RYTHME,
            size = 112.dp
        )
    }
    Spacer(Modifier.height(24.dp))
    Text("Bienvenue !", style = MaterialTheme.typography.displaySmall)
    Text(
        "Moi c'est ${com.kyizz.kcalyou.ui.mascot.Pierrot.NAME}, je vais t'accompagner. 🪨",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(8.dp))
    Spacer(Modifier.height(12.dp))
    Text(
        text = "Réponds à quelques questions : on calcule tes besoins en calories et en macros, puis tu pourras ajouter tes repas en photo, à l'écrit ou à la voix.",
        style = MaterialTheme.typography.bodyLarge,
        color = KcalTheme.colors.muted
    )
    Spacer(Modifier.height(24.dp))
    KcalCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                text = "100 % local : aucun compte, tes données restent sur ton téléphone.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun PrenomStep(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    StepHeader("Comment t'appelles-tu ?", "Pour personnaliser ton accueil chaque jour.")
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text("Ton prénom") },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall,
        shape = RoundedCornerShape(20.dp),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(onNext = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = KcalTheme.colors.cardBackground,
            unfocusedContainerColor = KcalTheme.colors.cardBackground
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
    )
}

@Composable
private fun NumberStep(
    title: String,
    subtitle: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    range: ClosedFloatingPointRange<Double>,
    defaultValue: Double,
    step: Double,
    allowDecimal: Boolean,
    onDone: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val parsed = value.replace(',', '.').toDoubleOrNull()
    val isInvalid = value.isNotEmpty() && (parsed == null || parsed !in range)

    fun format(v: Double): String =
        if (allowDecimal) {
            val rounded = (v * 10).roundToInt() / 10.0
            if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString().replace('.', ',')
        } else {
            v.roundToInt().toString()
        }

    fun adjust(delta: Double) {
        val base = parsed ?: defaultValue
        onValueChange(format((base + delta).coerceIn(range.start, range.endInclusive)))
    }

    StepHeader(title, subtitle)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        FilledTonalIconButton(onClick = { adjust(-step) }, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Rounded.Remove, contentDescription = "Diminuer")
        }
        Spacer(Modifier.width(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            BasicTextField(
                value = value,
                onValueChange = { input ->
                    val filtered = input.filterIndexed { i, c ->
                        c.isDigit() || (allowDecimal && (c == ',' || c == '.') &&
                            input.take(i).none { it == ',' || it == '.' })
                    }.take(if (allowDecimal) 5 else 3)
                    onValueChange(filtered)
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.displayLarge.copy(
                    textAlign = TextAlign.Center,
                    color = if (isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = {
                    focusManager.clearFocus()
                    onDone()
                }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) {
                            Text(
                                text = format(defaultValue),
                                style = MaterialTheme.typography.displayLarge,
                                color = KcalTheme.colors.muted.copy(alpha = 0.35f),
                                textAlign = TextAlign.Center
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .widthIn(min = 80.dp, max = 170.dp)
                    .focusRequester(focusRequester)
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.titleLarge,
                color = KcalTheme.colors.muted,
                modifier = Modifier.padding(start = 6.dp, bottom = 12.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        FilledTonalIconButton(onClick = { adjust(step) }, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = "Augmenter")
        }
    }

    Spacer(Modifier.height(16.dp))
    Text(
        text = if (isInvalid) {
            "Valeur attendue entre ${format(range.start)} et ${format(range.endInclusive)} $unit"
        } else {
            "Touche le chiffre pour le saisir, ou utilise − / +"
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (isInvalid) MaterialTheme.colorScheme.error else KcalTheme.colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun OptionCard(
    emoji: String,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    description: String? = null
) {
    val colors = KcalTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(20.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(if (selected) colors.selectedContainer else colors.cardBackground)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) primary else colors.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Text(emoji, fontSize = 24.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            }
        }
        if (selected) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = "Sélectionné", tint = primary)
        }
    }
}

@Composable
private fun RecapStep(
    prenom: String,
    age: Int,
    poids: Double,
    taille: Int,
    sexe: Sexe,
    activite: NiveauActivite,
    objectif: Objectif,
    masseGrassePct: Double?,
    remindersCount: Int
) {
    val targets = remember(age, poids, taille, sexe, activite, objectif, masseGrassePct) {
        NutritionCalculator.calculate(poids, taille, age, sexe, activite, objectif, masseGrassePct)
    }
    StepHeader(
        "Ton plan est prêt, $prenom ✨",
        if (targets.usesBodyComposition) {
            "Calculé avec la formule de Katch-McArdle, grâce à ta composition corporelle."
        } else {
            "Calculé avec la formule de Mifflin-St Jeor."
        }
    )

    KcalCard(modifier = Modifier.fillMaxWidth()) {
        Text("Objectif quotidien", style = MaterialTheme.typography.labelLarge, color = KcalTheme.colors.muted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(formatKcal(targets.calories), style = MaterialTheme.typography.displayMedium)
            Text(
                " kcal",
                style = MaterialTheme.typography.titleMedium,
                color = KcalTheme.colors.muted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MacroPill("🍗", "Protéines", targets.proteines, Modifier.weight(1f))
            MacroPill("🍞", "Glucides", targets.glucides, Modifier.weight(1f))
            MacroPill("🥑", "Lipides", targets.lipides, Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(12.dp))
    KcalCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        RecapLine("Métabolisme de base", "${formatKcal(targets.bmr)} kcal")
        RecapLine("Dépense totale (${activite.label.lowercase()})", "${formatKcal(targets.tdee)} kcal")
        RecapLine(
            "Ajustement objectif",
            when {
                objectif.ajustementKcal > 0 -> "+${objectif.ajustementKcal} kcal"
                objectif.ajustementKcal < 0 -> "${objectif.ajustementKcal} kcal"
                else -> "0 kcal"
            }
        )
        RecapLine(
            "Rappels de repas",
            when (remindersCount) {
                0 -> "Aucun"
                1 -> "1 rappel"
                else -> "$remindersCount rappels"
            }
        )
    }
}

/** Composition corporelle : étape entièrement facultative. */
@Composable
private fun CompositionStep(
    fatText: String,
    onFatChange: (String) -> Unit,
    fatError: Boolean,
    muscleText: String,
    onMuscleChange: (String) -> Unit,
    muscleError: Boolean,
    waterText: String,
    onWaterChange: (String) -> Unit,
    waterError: Boolean
) {
    StepHeader(
        "Ta composition corporelle",
        "Facultatif. Si tu as une balance impédancemètre ou un bilan récent, ces valeurs affinent le calcul de ton métabolisme et l'estimation des calories dépensées en sport."
    )
    UnitTextField(
        value = fatText,
        onValueChange = onFatChange,
        label = "Masse grasse",
        unit = "%",
        isError = fatError,
        errorText = "Entre 3 et 70 %"
    )
    Spacer(Modifier.height(12.dp))
    UnitTextField(
        value = muscleText,
        onValueChange = onMuscleChange,
        label = "Masse musculaire",
        unit = "kg",
        isError = muscleError,
        errorText = "Valeur inférieure à ton poids"
    )
    Spacer(Modifier.height(12.dp))
    UnitTextField(
        value = waterText,
        onValueChange = onWaterChange,
        label = "Eau corporelle",
        unit = "%",
        isError = waterError,
        errorText = "Entre 30 et 80 %"
    )
    Spacer(Modifier.height(16.dp))
    Text(
        "Tu ne connais pas ces valeurs ? Aucun problème, passe cette étape : tu pourras les ajouter plus tard dans « Progression ».",
        style = MaterialTheme.typography.bodySmall,
        color = KcalTheme.colors.muted
    )
}

@Composable
private fun MacroPill(emoji: String, label: String, grams: Int, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = 12.dp)
    ) {
        Text(emoji, fontSize = 20.sp)
        Text("$grams g", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = KcalTheme.colors.muted)
    }
}

@Composable
private fun RecapLine(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = KcalTheme.colors.muted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}
