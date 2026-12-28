package com.kyizz.kcalyou.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kyizz.kcalyou.BuildConfig
import com.kyizz.kcalyou.data.ai.ApiKeyStore
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.data.local.SettingsEntity
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.local.ThemeMode
import com.kyizz.kcalyou.data.local.UserEntity
import com.kyizz.kcalyou.data.nutrition.ExpenditureEstimate
import kotlin.math.roundToInt
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import com.kyizz.kcalyou.reminders.NotificationHelper
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.components.ReminderRow
import com.kyizz.kcalyou.ui.components.UnitTextField
import com.kyizz.kcalyou.ui.components.formatKcal
import com.kyizz.kcalyou.ui.components.rememberNotificationPermissionRequester
import com.kyizz.kcalyou.ui.theme.KcalTheme

/** Actions déclenchées depuis l'écran de réglages. */
data class SettingsActions(
    val onBack: () -> Unit,
    val onOpenProgress: () -> Unit,
    val onUpdateProfile: (prenom: String, age: Int, sexe: Sexe, activite: NiveauActivite, objectif: Objectif) -> Unit,
    val onSetTargets: (custom: Boolean, kcal: Int, p: Int, g: Int, l: Int) -> Unit,
    val onUpdateSettings: ((SettingsEntity) -> SettingsEntity) -> Unit,
    val onUpdateReminder: (ReminderEntity) -> Unit,
    val onTestReminder: () -> Unit,
    val onReplayTutorial: () -> Unit,
    val onWipeAll: () -> Unit,
    val onOpenWhatsNew: () -> Unit,
    val onSetGalleryCleanup: (Boolean) -> Unit,
    val onOpenApiKey: () -> Unit
)

private enum class ProfileDialog { PRENOM, AGE, SEXE, ACTIVITE, OBJECTIF }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    user: UserEntity,
    settings: SettingsEntity,
    reminders: List<ReminderEntity>,
    actions: SettingsActions,
    apiKey: String,
    expenditure: ExpenditureEstimate? = null
) {
    val colors = KcalTheme.colors
    val context = LocalContext.current
    var profileDialog by rememberSaveable { mutableStateOf<ProfileDialog?>(null) }
    var showWipeConfirm by rememberSaveable { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(NotificationHelper.canNotify(context)) }
    var pendingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = NotificationHelper.canNotify(context)
    }

    val requestNotifications = rememberNotificationPermissionRequester { granted ->
        notificationsAllowed = NotificationHelper.canNotify(context)
        val reminder = pendingReminder
        pendingReminder = null
        if (granted && reminder != null) actions.onUpdateReminder(reminder)
    }

    fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun updateProfile(
        prenom: String = user.prenom,
        age: Int = user.age,
        sexe: Sexe = user.sexe,
        activite: NiveauActivite = user.niveauActivite,
        objectif: Objectif = user.objectif
    ) = actions.onUpdateProfile(prenom, age, sexe, activite, objectif)

    Scaffold(
        containerColor = colors.screenBackground,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text("Réglages", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.screenBackground)
            )
        }
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            // ------------------------------------------------------------ Profil
            SectionTitle("👤  Profil")
            KcalCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                SettingRow("Prénom", user.prenom) { profileDialog = ProfileDialog.PRENOM }
                RowDivider()
                SettingRow("Âge", "${user.age} ans") { profileDialog = ProfileDialog.AGE }
                RowDivider()
                SettingRow("Sexe", user.sexe.label) { profileDialog = ProfileDialog.SEXE }
                RowDivider()
                SettingRow("Niveau d'activité", user.niveauActivite.label) { profileDialog = ProfileDialog.ACTIVITE }
                RowDivider()
                SettingRow("Objectif", "${user.objectif.emoji} ${user.objectif.label}") { profileDialog = ProfileDialog.OBJECTIF }
                RowDivider()
                SettingRow("Poids, taille et composition", "${"%.1f".format(user.poidsKg)} kg · ${user.tailleCm} cm", onClick = actions.onOpenProgress)
            }

            // ------------------------------------------------------------ Objectifs
            SectionTitle("🎯  Objectifs quotidiens")
            TargetsCard(user = user, expenditure = expenditure, onSetTargets = actions.onSetTargets)

            // ------------------------------------------------------------ Activité physique
            SectionTitle("🏃  Activité physique")
            KcalCard(contentPadding = PaddingValues(16.dp)) {
                SwitchRow(
                    title = "Bonus sport",
                    subtitle = "Le sport qui dépasse ton activité habituelle agrandit ton objectif du jour. Le reste y est déjà compris.",
                    checked = settings.bonusActivite,
                    onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(bonusActivite = checked) } }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Part des calories sportives ajoutée",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (settings.bonusActivite) MaterialTheme.colorScheme.onSurface else colors.muted
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50, 75, 100).forEach { pct ->
                        FilterChip(
                            selected = settings.partBonusPct == pct,
                            enabled = settings.bonusActivite,
                            onClick = { actions.onUpdateSettings { it.copy(partBonusPct = pct) } },
                            label = { Text("$pct %") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.selectedContainer)
                        )
                    }
                }
                Text(
                    "Les estimations de dépense sont souvent un peu optimistes : 50 à 75 % est un choix prudent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }

            // ------------------------------------------------------------ Rappels
            SectionTitle("🔔  Rappels de repas")
            KcalCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                if (!notificationsAllowed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Les notifications sont désactivées : aucun rappel ne s'affichera.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) requestNotifications() else openAppNotificationSettings()
                        }) { Text("Autoriser") }
                    }
                    RowDivider()
                }
                reminders.forEach { reminder ->
                    ReminderRow(
                        reminder = reminder,
                        onChange = { updated ->
                            if (updated.enabled && !notificationsAllowed) {
                                pendingReminder = updated
                                requestNotifications()
                            } else {
                                actions.onUpdateReminder(updated)
                            }
                        }
                    )
                }
                RowDivider()
                SwitchRow(
                    title = "Rappels intelligents",
                    subtitle = "Pas de rappel si le repas est déjà noté.",
                    checked = settings.rappelsIntelligents,
                    onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(rappelsIntelligents = checked) } },
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                OutlinedButton(
                    onClick = actions.onTestReminder,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) { Text("Envoyer un rappel de test") }
            }

            // ------------------------------------------------------------ Apparence
            SectionTitle("🎨  Apparence")
            KcalCard(contentPadding = PaddingValues(16.dp)) {
                Text("Thème", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { actions.onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.selectedContainer)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                SwitchRow(
                    title = "Couleurs Material You",
                    subtitle = if (dynamicAvailable) "Utiliser les couleurs de ton fond d'écran." else "Disponible à partir d'Android 12.",
                    checked = settings.couleursDynamiques && dynamicAvailable,
                    enabled = dynamicAvailable,
                    onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(couleursDynamiques = checked) } }
                )
            }

            // ------------------------------------------------------------ Photos
            SectionTitle("📷  Photos de repas")
            KcalCard(contentPadding = PaddingValues(16.dp)) {
                SwitchRow(
                    title = "Nettoyer les photos de galerie",
                    subtitle = "Le lendemain, la copie dans l'app est effacée et l'original t'est proposé pour la corbeille (récupérable 30 jours)." +
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) " La corbeille nécessite Android 11." else "",
                    checked = settings.nettoyageGalerie,
                    onCheckedChange = actions.onSetGalleryCleanup
                )
            }

            // ------------------------------------------------------------ Analyse par IA
            SectionTitle("🔑  Analyse par IA")
            KcalCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                SettingRow("Clé API Gemini", ApiKeyStore.masked(apiKey), onClick = actions.onOpenApiKey)
            }

            // ------------------------------------------------------------ Aide & données
            SectionTitle("🧭  Aide et données")
            KcalCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                SettingRow("Nouveautés", "Version ${BuildConfig.VERSION_NAME} et historique des mises à jour", onClick = actions.onOpenWhatsNew)
                RowDivider()
                SettingRow("Revoir la visite guidée", null, onClick = actions.onReplayTutorial)
                RowDivider()
                SettingRow(
                    "Effacer toutes mes données",
                    "Repas, photos, activités, mesures, clé API",
                    destructive = true
                ) { showWipeConfirm = true }
            }

            // ------------------------------------------------------------ À propos
            SectionTitle("ℹ️  À propos")
            KcalCard(contentPadding = PaddingValues(16.dp)) {
                Text("Kcalyou ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "100 % local : tes données restent sur ce téléphone. Seules les photos, textes et messages vocaux que tu analyses sont envoyés à Google Gemini (modèle ${GeminiNutritionService.MODEL_NAME}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }
        }
    }

    // ------------------------------------------------------------ Dialogues du profil
    when (profileDialog) {
        ProfileDialog.PRENOM -> TextInputDialog(
            title = "Prénom",
            initial = user.prenom,
            keyboardType = KeyboardType.Text,
            validate = { it.trim().length in 1..30 },
            onDismiss = { profileDialog = null },
            onConfirm = {
                updateProfile(prenom = it.trim())
                profileDialog = null
            }
        )
        ProfileDialog.AGE -> TextInputDialog(
            title = "Âge",
            initial = user.age.toString(),
            keyboardType = KeyboardType.Number,
            suffix = "ans",
            validate = { it.toIntOrNull()?.let { a -> a in NutritionCalculator.AGE_RANGE } == true },
            onDismiss = { profileDialog = null },
            onConfirm = {
                updateProfile(age = it.toInt())
                profileDialog = null
            }
        )
        ProfileDialog.SEXE -> ChoiceDialog(
            title = "Sexe",
            options = Sexe.entries,
            selected = user.sexe,
            label = { "${it.emoji}  ${it.label}" },
            onDismiss = { profileDialog = null },
            onSelect = {
                updateProfile(sexe = it)
                profileDialog = null
            }
        )
        ProfileDialog.ACTIVITE -> ChoiceDialog(
            title = "Niveau d'activité",
            options = NiveauActivite.entries,
            selected = user.niveauActivite,
            label = { "${it.emoji}  ${it.label}" },
            description = { it.description },
            onDismiss = { profileDialog = null },
            onSelect = {
                updateProfile(activite = it)
                profileDialog = null
            }
        )
        ProfileDialog.OBJECTIF -> ChoiceDialog(
            title = "Objectif",
            options = Objectif.entries,
            selected = user.objectif,
            label = { "${it.emoji}  ${it.label}" },
            description = { it.description },
            onDismiss = { profileDialog = null },
            onSelect = {
                updateProfile(objectif = it)
                profileDialog = null
            }
        )
        null -> Unit
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Tout effacer ?") },
            text = {
                Text("Tous tes repas, photos, activités, mesures, réglages et ta clé API seront définitivement supprimés de ce téléphone. Cette action est irréversible.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showWipeConfirm = false
                    actions.onWipeAll()
                }) { Text("Tout effacer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("Annuler") } }
        )
    }
}

/** Objectifs : calcul automatique ou valeurs personnalisées. */
@Composable
private fun TargetsCard(user: UserEntity, expenditure: ExpenditureEstimate?, onSetTargets: (Boolean, Int, Int, Int, Int) -> Unit) {
    val colors = KcalTheme.colors
    var custom by remember(user.ciblesPersonnalisees) { mutableStateOf(user.ciblesPersonnalisees) }
    var kcalText by remember(user) { mutableStateOf(user.caloriesCibles.toString()) }
    var protText by remember(user) { mutableStateOf(user.proteinesCibles.toString()) }
    var carbText by remember(user) { mutableStateOf(user.glucidesCibles.toString()) }
    var fatText by remember(user) { mutableStateOf(user.lipidesCibles.toString()) }
    val auto = remember(user, expenditure) { NutritionCalculator.targetsFor(user, expenditure) }

    KcalCard(contentPadding = PaddingValues(16.dp)) {
        Text(
            "Les objectifs affichés sur ton accueil. Choisis comment ils sont fixés :",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = !custom,
                onClick = {
                    if (custom) {
                        custom = false
                        onSetTargets(false, 0, 0, 0, 0)
                    }
                },
                label = { Text("Automatique") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.selectedContainer),
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = custom,
                onClick = { custom = true },
                label = { Text("Personnalisés") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.selectedContainer),
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            if (custom) "Tu fixes toi-même tes objectifs ; ils ne bougent plus quand ton profil change."
            else "Calculés à partir de ton profil, et recalculés à chaque changement de profil ou nouvelle pesée.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )
        Spacer(Modifier.height(12.dp))
        if (custom) {
            val kcal = kcalText.toIntOrNull()
            val p = protText.toIntOrNull()
            val g = carbText.toIntOrNull()
            val l = fatText.toIntOrNull()
            UnitTextField(kcalText, { kcalText = it }, "Calories", "kcal", allowDecimal = false,
                isError = kcal == null || kcal !in 800..8000, errorText = "Entre 800 et 8000")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitTextField(protText, { protText = it }, "Prot.", "g", Modifier.weight(1f), allowDecimal = false, isError = p == null)
                UnitTextField(carbText, { carbText = it }, "Gluc.", "g", Modifier.weight(1f), allowDecimal = false, isError = g == null)
                UnitTextField(fatText, { fatText = it }, "Lip.", "g", Modifier.weight(1f), allowDecimal = false, isError = l == null)
            }
            if (p != null && g != null && l != null) {
                val fromMacros = p * 4 + g * 4 + l * 9
                Text(
                    "Les macros représentent ${formatKcal(fromMacros)} kcal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (kcal != null && kotlin.math.abs(fromMacros - kcal) > 150) MaterialTheme.colorScheme.error else colors.muted
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onSetTargets(true, kcal ?: 0, p ?: 0, g ?: 0, l ?: 0) },
                enabled = kcal != null && kcal in 800..8000 && p != null && g != null && l != null,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Enregistrer mes objectifs") }
        } else {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                TargetValue("Calories", "${formatKcal(user.caloriesCibles)}")
                TargetValue("Prot.", "${user.proteinesCibles} g")
                TargetValue("Gluc.", "${user.glucidesCibles} g")
                TargetValue("Lip.", "${user.lipidesCibles} g")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Métabolisme de base ${formatKcal(auto.bmr)} kcal · dépense ${formatKcal(auto.tdee)} kcal (" +
                    (if (auto.usesBodyComposition) "Katch-McArdle" else "Mifflin-St Jeor") + ")",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (expenditure != null) {
                    "Dépense ajustée sur tes ${expenditure.spanDays} derniers jours de pesées et de repas " +
                        "(mesure ${formatKcal(expenditure.measuredTdee)} kcal, " +
                        "fiabilité ${(expenditure.confidence * 100).roundToInt()} %)."
                } else {
                    "Pour l'instant, c'est une formule. Note tes repas et pèse-toi 2 à 3 fois par semaine : " +
                        "après 2 semaines, ta dépense réelle prendra peu à peu le relais."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }
    }
}

@Composable
private fun TargetValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        Text(label, style = MaterialTheme.typography.labelSmall, color = KcalTheme.colors.muted)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = KcalTheme.colors.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun SettingRow(
    title: String,
    value: String?,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodySmall, color = KcalTheme.colors.muted)
            }
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = KcalTheme.colors.muted
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = KcalTheme.colors.muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    keyboardType: KeyboardType,
    validate: (String) -> Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    suffix: String? = null
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val valid = validate(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = if (keyboardType == KeyboardType.Number) it.filter(Char::isDigit).take(3) else it.take(30) },
                singleLine = true,
                isError = !valid,
                suffix = suffix?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    capitalization = KeyboardCapitalization.Words
                ),
                shape = RoundedCornerShape(16.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = valid) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
    description: ((T) -> String)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
                            .padding(vertical = 8.dp)
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(label(option), style = MaterialTheme.typography.bodyLarge)
                            description?.let {
                                Text(it(option), style = MaterialTheme.typography.bodySmall, color = KcalTheme.colors.muted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}
