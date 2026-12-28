package com.kyizz.kcalyou.ui

import android.graphics.Bitmap
import com.kyizz.kcalyou.data.local.ActivityEntity
import com.kyizz.kcalyou.data.local.BodyMeasurementEntity
import com.kyizz.kcalyou.data.local.CaloriesSource
import com.kyizz.kcalyou.data.local.Intensite
import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.data.local.SettingsEntity
import com.kyizz.kcalyou.data.local.SportType
import com.kyizz.kcalyou.data.local.UserEntity
import com.kyizz.kcalyou.data.nutrition.ExpenditureEstimate
import java.time.LocalDate

/** Totaux consommés sur une journée. */
data class DayTotals(
    val calories: Int = 0,
    val proteines: Int = 0,
    val glucides: Int = 0,
    val lipides: Int = 0
)

/** Un mini-anneau du récapitulatif hebdomadaire. */
data class DaySummary(
    val date: LocalDate,
    val letter: String,
    val calories: Int,
    /** consommé / objectif (0 si pas d'objectif), non borné : > 1 si dépassé. */
    val progress: Float,
    val isToday: Boolean,
    val isSelected: Boolean,
    val isFuture: Boolean,
    val hasMeals: Boolean
)

/** État complet du Dashboard. */
data class MainUiState(
    val isLoading: Boolean = true,
    val user: UserEntity? = null,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val greeting: String = "",
    val subtitle: String = "",
    val totals: DayTotals = DayTotals(),
    val mealsByType: Map<MealType, List<MealEntity>> = MealType.entries.associateWith { emptyList() },
    val week: List<DaySummary> = emptyList(),
    val weekLabel: String = "",
    val canGoToNextWeek: Boolean = false,
    // ---- Activités physiques du jour affiché
    val activities: List<ActivityEntity> = emptyList(),
    /** Calories dépensées en activité (brut). */
    val activityKcal: Int = 0,
    /** Calories ajoutées à l'objectif : la part choisie de ce qui dépasse [includedSportKcal]. */
    val bonusKcal: Int = 0,
    /** Sport habituel déjà compris dans l'objectif de base (kcal/jour). */
    val includedSportKcal: Int = 0,
    /** Dépense réelle mesurée (repas + pesées), null tant qu'il manque des données. */
    val expenditure: ExpenditureEstimate? = null,
    // ---- Réglages, rappels, progression
    val settings: SettingsEntity = SettingsEntity(),
    val reminders: List<ReminderEntity> = ReminderEntity.defaults(),
    val measurements: List<BodyMeasurementEntity> = emptyList(),
    // ---- Mascotte
    val pierrotMood: com.kyizz.kcalyou.ui.mascot.PierrotMood = com.kyizz.kcalyou.ui.mascot.PierrotMood.SOMMEIL,
    val streakDays: Int = 0
) {
    val isViewingToday: Boolean get() = selectedDate == today
    val needsOnboarding: Boolean get() = !isLoading && (user == null || !user.onboardingTermine)
    val needsTutorial: Boolean get() = !isLoading && user != null && user.onboardingTermine && !user.tutoTermine
    /** Objectif du jour = cible de base + bonus sport. */
    val effectiveTarget: Int get() = (user?.caloriesCibles ?: 0) + bonusKcal
    val remainingCalories: Int get() = effectiveTarget - totals.calories

    fun caloriesFor(type: MealType): Int = mealsByType[type].orEmpty().sumOf { it.calories }
}

/** Formulaire d'ajout / modification d'une activité physique. Visible si [visible]. */
data class ActivityFormState(
    val visible: Boolean = false,
    val editingId: Long? = null,
    val sport: SportType? = null,
    val description: String = "",
    val dureeMin: Int = 30,
    val intensite: Intensite = Intensite.MODEREE,
    /** Champ des calories (modifiable par l'utilisateur). */
    val caloriesText: String = "",
    /** Valeur proposée par l'estimation (IA ou MET). */
    val estimatedCalories: Int? = null,
    val estimatedName: String? = null,
    val source: CaloriesSource? = null,
    val isEstimating: Boolean = false,
    /** L'utilisateur a choisi de saisir les calories lui-même. */
    val manualEntry: Boolean = false,
    val errorMessage: String? = null,
    /** Message informatif (ex. : estimation hors-ligne utilisée). */
    val infoMessage: String? = null
) {
    val calories: Int? get() = caloriesText.trim().toIntOrNull()?.takeIf { it in 1..5000 }
    val canEstimate: Boolean
        get() = sport != null && dureeMin > 0 && !isEstimating &&
            (sport != SportType.AUTRE || description.isNotBlank())
    val showCaloriesField: Boolean get() = manualEntry || estimatedCalories != null
    val canSave: Boolean get() = sport != null && dureeMin > 0 && calories != null && !isEstimating
}

/**
 * Mode affiché dans le ModalBottomSheet d'ajout. PHOTO = aperçu + précisions facultatives,
 * RESULT = résultat de l'IA à valider (modifiable au crayon).
 */
enum class AddMode { CHOIX, TEXTE, VOCAL, PHOTO, DUPLIQUER, RESULT }

/** Duplication d'un repas déjà noté : choix du jour, puis du repas (aucun appel à l'IA). */
data class DuplicateState(
    val isLoading: Boolean = false,
    val days: List<com.kyizz.kcalyou.data.local.MealDayCount> = emptyList(),
    /** Jour choisi (null = étape du choix du jour). */
    val day: LocalDate? = null,
    val meals: List<MealEntity> = emptyList(),
    /** Repas recopié dans l'étape de validation (nom affiché). */
    val sourceName: String? = null
)

/** Valeurs d'un repas en cours de validation / modification (champs texte éditables). */
data class MealReview(
    val nom: String,
    val calories: String,
    val proteines: String,
    val glucides: String,
    val lipides: String,
    /** Portions supposées par l'IA ("Riz cuit 180 g · Poulet 130 g"), pour repérer une erreur. */
    val portions: String? = null
) {
    private fun grams(v: String) = v.trim().toIntOrNull()

    /** Calories calculées à partir des macros (4 / 4 / 9 kcal par gramme). */
    fun macrosKcal(): Int = (grams(proteines) ?: 0) * 4 + (grams(glucides) ?: 0) * 4 + (grams(lipides) ?: 0) * 9

    fun isValid(): Boolean =
        nom.isNotBlank() &&
            calories.trim().toIntOrNull()?.let { it in 1..10_000 } == true &&
            listOf(proteines, glucides, lipides).all { g -> grams(g)?.let { it in 0..1_000 } == true }

    companion object {
        fun from(r: com.kyizz.kcalyou.data.ai.NutritionResult) = MealReview(
            r.nom, r.calories.toString(), r.proteines.toString(), r.glucides.toString(), r.lipides.toString(), r.portions
        )

        fun from(m: MealEntity) = MealReview(
            m.nom, m.calories.toString(), m.proteines.toString(), m.glucides.toString(), m.lipides.toString()
        )
    }
}

/** État de la modale d'ajout de repas. La modale est visible tant que selectedMealType != null. */
data class AddMealUiState(
    val selectedMealType: MealType? = null,
    val mode: AddMode = AddMode.CHOIX,
    val text: String = "",
    val isAnalyzing: Boolean = false,
    val analyzingLabel: String = "",
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    /** Niveau sonore lissé 0..1 pour l'indicateur visuel du micro. */
    val amplitude: Float = 0f,
    val errorMessage: String? = null,
    /** true si l'erreur affichée vient d'une permission refusée (affiche un bouton Réglages). */
    val permissionDenied: Boolean = false,
    // ---- Étape photo : aperçu + précisions facultatives
    val photoPreview: Bitmap? = null,
    val isPreparingPhoto: Boolean = false,
    val photoNote: String = "",
    /** Durée de la précision vocale jointe à la photo (0 = aucune). */
    val photoVoiceDurationMs: Long = 0L,
    // ---- Étape de validation
    val review: MealReview? = null,
    val reviewFromMode: AddMode = AddMode.CHOIX,
    val reviewPhoto: Bitmap? = null,
    val isEditingReview: Boolean = false,
    // ---- Duplication d'un repas existant
    val duplicate: DuplicateState = DuplicateState(),
    // ---- Brouillon récupérable (aperçu affiché dans un bandeau)
    val draftPreview: String? = null
) {
    val hasPhotoDetails: Boolean get() = photoNote.isNotBlank() || photoVoiceDurationMs > 0L
}

/** Ajout ou remplacement de la clé API Gemini. */
data class ApiKeyUiState(
    val isChecking: Boolean = false,
    val error: String? = null,
    /** Clé non vérifiable (hors ligne…) : l'utilisateur peut l'enregistrer quand même. */
    val canForce: Boolean = false
)

/** Événements ponctuels consommés par l'UI (Snackbar). */
sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
}
