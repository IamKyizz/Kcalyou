package com.kyizz.kcalyou.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.kyizz.kcalyou.data.local.GalleryCleanupEntity
import com.kyizz.kcalyou.ui.mascot.PierrotMood
import com.kyizz.kcalyou.ui.whatsnew.WHATS_NEW_VERSION
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kyizz.kcalyou.KcalApp
import com.kyizz.kcalyou.data.ai.ApiKeyCheck
import com.kyizz.kcalyou.data.ai.ApiKeyStore
import com.kyizz.kcalyou.data.ai.GeminiNutritionService
import com.kyizz.kcalyou.data.ai.NutritionResult
import com.kyizz.kcalyou.data.audio.AudioRecorderHelper
import com.kyizz.kcalyou.data.ai.ActivityEstimateRequest
import com.kyizz.kcalyou.data.local.ActivityEntity
import com.kyizz.kcalyou.data.local.AppDao
import com.kyizz.kcalyou.data.local.BodyMeasurementEntity
import com.kyizz.kcalyou.data.local.CaloriesSource
import com.kyizz.kcalyou.data.local.DailyActivityTotal
import com.kyizz.kcalyou.data.local.DailyTotals
import com.kyizz.kcalyou.data.local.Intensite
import com.kyizz.kcalyou.data.local.MealEntity
import com.kyizz.kcalyou.data.local.MealType
import com.kyizz.kcalyou.data.local.NiveauActivite
import com.kyizz.kcalyou.data.local.Objectif
import com.kyizz.kcalyou.data.local.ReminderEntity
import com.kyizz.kcalyou.data.local.SettingsEntity
import com.kyizz.kcalyou.data.local.Sexe
import com.kyizz.kcalyou.data.local.SportType
import com.kyizz.kcalyou.data.local.UserEntity
import com.kyizz.kcalyou.data.nutrition.DayValue
import com.kyizz.kcalyou.data.nutrition.ExpenditureEstimate
import com.kyizz.kcalyou.data.nutrition.ExpenditureEstimator
import com.kyizz.kcalyou.data.nutrition.NutritionCalculator
import com.kyizz.kcalyou.reminders.NotificationHelper
import com.kyizz.kcalyou.reminders.ReminderScheduler
import com.kyizz.kcalyou.ui.onboarding.QuizAnswers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kyizz.kcalyou.util.DateUtils
import com.kyizz.kcalyou.util.Greeting
import com.kyizz.kcalyou.util.ImageUtils
import com.kyizz.kcalyou.util.UserFacingException
import com.kyizz.kcalyou.util.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    private val dao: AppDao,
    private val gemini: GeminiNutritionService,
    private val recorder: AudioRecorderHelper,
    private val apiKeys: ApiKeyStore
) : ViewModel() {

    // ------------------------------------------------------------------ Sources d'état

    /** Horloge interne : rafraîchit le message d'accueil et détecte le passage à minuit. */
    private val now = MutableStateFlow(LocalDateTime.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())

    /** Résultat du chargement du profil : null = pas encore chargé. */
    private sealed interface UserLoad {
        data object Loading : UserLoad
        data class Loaded(val user: UserEntity?) : UserLoad
    }

    private val userFlow: Flow<UserLoad> = dao.observeUser().map { UserLoad.Loaded(it) }

    private val mealsFlow: Flow<List<MealEntity>> = selectedDate
        .flatMapLatest { date -> dao.observeMealsForDay(DateUtils.toStorage(date)) }

    private val weekTotalsFlow: Flow<List<DailyTotals>> = selectedDate
        .map { DateUtils.weekStart(it) }
        .distinctUntilChanged()
        .flatMapLatest { start ->
            dao.observeDailyTotals(DateUtils.toStorage(start), DateUtils.toStorage(start.plusDays(6)))
        }

    private data class Base(
        val userLoad: UserLoad,
        val date: LocalDate,
        val meals: List<MealEntity>,
        val weekTotals: List<DailyTotals>,
        val dateTime: LocalDateTime
    )

    private data class Extras(
        val settings: SettingsEntity,
        val reminders: List<ReminderEntity>,
        val activities: List<ActivityEntity>,
        val weekActivity: List<DailyActivityTotal>,
        val measurements: List<BodyMeasurementEntity>
    )

    private val activitiesFlow: Flow<List<ActivityEntity>> = selectedDate
        .flatMapLatest { date -> dao.observeActivitiesForDay(DateUtils.toStorage(date)) }

    private val weekActivityFlow: Flow<List<DailyActivityTotal>> = selectedDate
        .map { DateUtils.weekStart(it) }
        .distinctUntilChanged()
        .flatMapLatest { start ->
            dao.observeDailyActivityTotals(DateUtils.toStorage(start), DateUtils.toStorage(start.plusDays(6)))
        }

    private val extrasFlow: Flow<Extras> = combine(
        dao.observeSettings().map { it ?: SettingsEntity() },
        dao.observeReminders().map { saved ->
            // Toujours 4 rappels (valeurs par défaut pour ceux qui ne sont pas encore enregistrés).
            ReminderEntity.defaults().map { def -> saved.firstOrNull { it.mealType == def.mealType } ?: def }
        },
        activitiesFlow,
        weekActivityFlow,
        dao.observeMeasurements()
    ) { settings, reminders, activities, weekActivity, measurements ->
        Extras(settings, reminders, activities, weekActivity, measurements)
    }

    private val baseFlow: Flow<Base> = combine(
        userFlow,
        selectedDate,
        mealsFlow,
        weekTotalsFlow,
        now
    ) { userLoad, date, meals, weekTotals, dateTime -> Base(userLoad, date, meals, weekTotals, dateTime) }

    /** Historique récent pour la mascotte : dernier repas noté et totaux des 60 derniers jours. */
    private data class History(
        val lastMealDay: String?,
        val totals: List<DailyTotals>,
        val activity: List<DailyActivityTotal>
    )

    private val historyFlow: Flow<History> = now
        .map { it.toLocalDate() }
        .distinctUntilChanged()
        .flatMapLatest { today ->
            val from = DateUtils.toStorage(today.minusDays(60))
            val to = DateUtils.toStorage(today)
            combine(
                dao.observeLastMealDay(),
                dao.observeDailyTotals(from, to),
                dao.observeDailyActivityTotals(from, to)
            ) { last, totals, activity -> History(last, totals, activity) }
        }

    val uiState: StateFlow<MainUiState> = combine(baseFlow, extrasFlow, historyFlow) { base, extras, history ->
        withMascot(buildState(base, extras, history), extras.settings, history)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    private val _addMealState = MutableStateFlow(AddMealUiState())
    val addMealState: StateFlow<AddMealUiState> = _addMealState.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private var analysisJob: Job? = null
    private var recordingTickerJob: Job? = null

    init {
        // Le lendemain de leur ajout, les copies de photos de galerie sont effacées.
        viewModelScope.launch {
            // Les objectifs suivent toujours la formule en vigueur et la dépense mesurée, sauf si
            // l'utilisateur a fixé des objectifs personnalisés.
            refreshTargets()
            delay(1_500)
            cleanupExpiredGalleryPhotos()
        }
        // Tick toutes les 30 s ; à minuit, si l'on regardait "aujourd'hui", on suit le nouveau jour.
        viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                val previous = now.value
                val current = LocalDateTime.now()
                if (current.toLocalDate() != previous.toLocalDate()) {
                    if (selectedDate.value == previous.toLocalDate()) selectedDate.value = current.toLocalDate()
                    refreshTargets()
                    cleanupExpiredGalleryPhotos()
                }
                now.value = current
            }
        }
    }

    private suspend fun refreshTargets() {
        val user = dao.getUser() ?: return
        val updated = recomputeTargets(user)
        if (updated != user) dao.upsertUser(updated)
    }

    /** Recalcule les cibles d'un profil avec la dépense mesurée sur les dernières semaines. */
    private suspend fun recomputeTargets(user: UserEntity): UserEntity {
        val today = LocalDate.now()
        val from = DateUtils.toStorage(today.minusDays(ExpenditureEstimator.WINDOW_DAYS))
        val to = DateUtils.toStorage(today)
        val expenditure = measureExpenditure(
            user,
            dao.observeMeasurements().first(),
            dao.observeDailyTotals(from, to).first(),
            dao.observeDailyActivityTotals(from, to).first(),
            today
        )
        return NutritionCalculator.recompute(user, expenditure)
    }

    private fun measureExpenditure(
        user: UserEntity,
        measurements: List<BodyMeasurementEntity>,
        totals: List<DailyTotals>,
        activity: List<DailyActivityTotal>,
        today: LocalDate
    ): ExpenditureEstimate? = NutritionCalculator.measureExpenditure(
        user = user,
        weighIns = measurements.map { DayValue(DateUtils.fromStorage(it.dateJour), it.poidsKg) },
        intake = totals.map { DayValue(DateUtils.fromStorage(it.dateJour), it.calories.toDouble()) },
        sport = activity.map { DayValue(DateUtils.fromStorage(it.dateJour), it.calories.toDouble()) },
        today = today
    )

    /** Série de jours réussis (85–100 % de l'objectif du jour) et humeur de Pierrot. */
    private fun withMascot(state: MainUiState, settings: SettingsEntity, history: History): MainUiState {
        val user = state.user ?: return state
        val today = state.today
        val totals = history.totals.associate { it.dateJour to it.calories }
        val activity = history.activity.associate { it.dateJour to it.calories }

        fun success(day: LocalDate): Boolean {
            val key = DateUtils.toStorage(day)
            val kcal = totals[key] ?: return false
            val target = user.caloriesCibles + bonusFor(activity[key] ?: 0, state.includedSportKcal, settings)
            if (kcal <= 0 || target <= 0) return false
            val p = kcal.toFloat() / target
            return p >= 0.85f && p <= 1f
        }

        var streak = 0
        var day = today.minusDays(1)
        while (streak < 60 && success(day)) {
            streak++
            day = day.minusDays(1)
        }
        if (success(today)) streak++

        val daysSinceLast = history.lastMealDay?.let {
            java.time.temporal.ChronoUnit.DAYS.between(DateUtils.fromStorage(it), today)
        }
        val progress = if (state.effectiveTarget > 0) state.totals.calories.toFloat() / state.effectiveTarget else 0f
        val mood = PierrotMood.compute(
            consumed = state.totals.calories,
            progress = progress,
            hour = LocalDateTime.now().hour,
            isToday = state.isViewingToday,
            daysSinceLastMeal = daysSinceLast,
            streak = streak
        )
        return state.copy(pierrotMood = mood, streakDays = streak)
    }

    /** Calories sportives réellement ajoutées à l'objectif selon les réglages. */
    private fun bonusFor(activityKcal: Int, includedKcal: Int, settings: SettingsEntity): Int =
        if (settings.bonusActivite) NutritionCalculator.sportBonus(activityKcal, includedKcal, settings.partBonusPct) else 0

    private fun buildState(base: Base, extras: Extras, history: History): MainUiState {
        val (userLoad, date, meals, weekTotals, dateTime) = base
        val user = (userLoad as? UserLoad.Loaded)?.user
        val today = dateTime.toLocalDate()
        val activityKcal = extras.activities.sumOf { it.calories }
        val expenditure = user?.let {
            measureExpenditure(it, extras.measurements, history.totals, history.activity, today)
        }
        val includedSport = user?.let { NutritionCalculator.includedSportKcal(it, expenditure) } ?: 0
        val bonus = bonusFor(activityKcal, includedSport, extras.settings)
        val activityByDay = extras.weekActivity.associate { it.dateJour to it.calories }

        val totals = DayTotals(
            calories = meals.sumOf { it.calories },
            proteines = meals.sumOf { it.proteines },
            glucides = meals.sumOf { it.glucides },
            lipides = meals.sumOf { it.lipides }
        )

        val target = user?.caloriesCibles ?: 0
        val totalsByDay = weekTotals.associateBy { it.dateJour }
        val week = DateUtils.weekDays(date).map { day ->
            val key = DateUtils.toStorage(day)
            val kcal = totalsByDay[key]?.calories ?: 0
            val dayTarget = target + bonusFor(activityByDay[key] ?: 0, includedSport, extras.settings)
            DaySummary(
                date = day,
                letter = DateUtils.dayLetter(day.dayOfWeek),
                calories = kcal,
                progress = if (dayTarget > 0) kcal.toFloat() / dayTarget else 0f,
                isToday = day == today,
                isSelected = day == date,
                isFuture = day.isAfter(today),
                hasMeals = kcal > 0
            )
        }

        return MainUiState(
            isLoading = userLoad is UserLoad.Loading,
            user = user,
            today = today,
            selectedDate = date,
            greeting = Greeting.title(user?.prenom.orEmpty(), dateTime.toLocalTime()),
            subtitle = Greeting.subtitle(totals.calories, target + bonus, date == today),
            totals = totals,
            mealsByType = MealType.entries.associateWith { type ->
                meals.filter { it.momentRepas == type }
            },
            week = week,
            weekLabel = DateUtils.weekRangeLabel(date),
            canGoToNextWeek = DateUtils.weekStart(date).isBefore(DateUtils.weekStart(today)),
            activities = extras.activities,
            activityKcal = activityKcal,
            bonusKcal = bonus,
            includedSportKcal = includedSport,
            expenditure = expenditure,
            settings = extras.settings,
            reminders = extras.reminders,
            measurements = extras.measurements
        )
    }

    // ------------------------------------------------------------------ Onboarding & tutoriel

    /**
     * Valide le quiz : calcule les besoins, enregistre le profil, la première mesure corporelle,
     * les rappels choisis (et les planifie) ainsi que les réglages par défaut.
     */
    fun completeOnboarding(answers: QuizAnswers) {
        viewModelScope.launch {
            try {
                if (answers.prenom.isBlank()) throw UserFacingException("Indique ton prénom.")
                if (answers.age !in NutritionCalculator.AGE_RANGE) throw UserFacingException("Âge invalide.")
                if (answers.poidsKg !in NutritionCalculator.POIDS_RANGE) throw UserFacingException("Poids invalide.")
                if (answers.tailleCm !in NutritionCalculator.TAILLE_RANGE) throw UserFacingException("Taille invalide.")

                val user = NutritionCalculator.buildUser(
                    answers.prenom, answers.age, answers.poidsKg, answers.tailleCm,
                    answers.sexe, answers.activite, answers.objectif,
                    answers.masseGrassePct, answers.masseMusculaireKg, answers.eauPct
                )
                // Nouvel utilisateur : l'écran "Nouveautés" ne lui est pas montré (il a la visite guidée).
                dao.upsertSettings(
                    (dao.getSettings() ?: SettingsEntity()).copy(derniereVersionVue = WHATS_NEW_VERSION)
                )
                dao.upsertReminders(answers.reminders)
                dao.insertMeasurement(
                    BodyMeasurementEntity(
                        timestamp = System.currentTimeMillis(),
                        dateJour = DateUtils.toStorage(LocalDate.now()),
                        poidsKg = answers.poidsKg,
                        tailleCm = answers.tailleCm,
                        masseGrassePct = answers.masseGrassePct,
                        masseMusculaireKg = answers.masseMusculaireKg,
                        eauPct = answers.eauPct
                    )
                )
                // Le profil en dernier : son apparition déclenche la navigation vers le Dashboard.
                dao.upsertUser(user)
                ReminderScheduler.applyAll(appContext, answers.reminders)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(e.toUserMessage(), isError = true))
            }
        }
    }

    fun completeTutorial() {
        viewModelScope.launch { dao.setTutoTermine(true) }
    }

    fun markWhatsNewSeen() {
        updateSettings { it.copy(derniereVersionVue = WHATS_NEW_VERSION) }
    }

    fun replayTutorial() {
        goToToday()
        viewModelScope.launch { dao.setTutoTermine(false) }
    }

    // ------------------------------------------------------------------ Réglages

    fun updateSettings(transform: (SettingsEntity) -> SettingsEntity) {
        viewModelScope.launch {
            val current = dao.getSettings() ?: SettingsEntity()
            dao.upsertSettings(transform(current))
        }
    }

    /** Active / désactive / change l'heure d'un rappel, puis (re)planifie l'alarme. */
    fun updateReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            dao.upsertReminders(listOf(reminder))
            if (reminder.enabled && reminder.weekTimes().any { it != null }) {
                ReminderScheduler.schedule(appContext, reminder)
            } else {
                ReminderScheduler.cancel(appContext, reminder.mealType)
            }
        }
    }

    /** Affiche immédiatement un rappel d'exemple (vérifie que les notifications passent). */
    fun sendTestReminder() {
        if (!NotificationHelper.canNotify(appContext)) {
            _events.trySend(UiEvent.ShowMessage("Les notifications sont désactivées pour Kcalyou. Autorise-les dans les réglages du téléphone.", isError = true))
            return
        }
        NotificationHelper.showMealReminder(appContext, MealType.fromHour(LocalDateTime.now().hour))
    }

    /** Modifie le profil ; les cibles sont recalculées (sauf cibles personnalisées). */
    fun updateProfile(
        prenom: String,
        age: Int,
        sexe: Sexe,
        activite: NiveauActivite,
        objectif: Objectif
    ) {
        viewModelScope.launch {
            try {
                val user = dao.getUser() ?: return@launch
                if (prenom.isBlank()) throw UserFacingException("Le prénom ne peut pas être vide.")
                if (age !in NutritionCalculator.AGE_RANGE) throw UserFacingException("Âge invalide.")
                val updated = recomputeTargets(
                    user.copy(prenom = prenom.trim(), age = age, sexe = sexe, niveauActivite = activite, objectif = objectif)
                )
                dao.upsertUser(updated)
                _events.send(UiEvent.ShowMessage("Profil mis à jour"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(e.toUserMessage(), isError = true))
            }
        }
    }

    /**
     * Cibles personnalisées : [custom] = true enregistre les valeurs saisies ; false revient au
     * calcul automatique.
     */
    fun setTargets(custom: Boolean, calories: Int, proteines: Int, glucides: Int, lipides: Int) {
        viewModelScope.launch {
            val user = dao.getUser() ?: return@launch
            val updated = if (custom) {
                if (calories !in 800..8000 || proteines !in 0..600 || glucides !in 0..1500 || lipides !in 0..500) {
                    _events.send(UiEvent.ShowMessage("Valeurs d'objectif invalides.", isError = true))
                    return@launch
                }
                user.copy(
                    ciblesPersonnalisees = true,
                    caloriesCibles = calories,
                    proteinesCibles = proteines,
                    glucidesCibles = glucides,
                    lipidesCibles = lipides
                )
            } else {
                recomputeTargets(user.copy(ciblesPersonnalisees = false))
            }
            dao.upsertUser(updated)
            _events.send(UiEvent.ShowMessage(if (custom) "Objectifs personnalisés enregistrés" else "Objectifs recalculés automatiquement"))
        }
    }

    /** Efface toutes les données (repas, photos, activités, mesures, rappels) : retour au quiz. */
    fun wipeAllData() {
        viewModelScope.launch {
            try {
                ReminderScheduler.cancelAll(appContext)
                withContext(Dispatchers.IO) {
                    java.io.File(appContext.filesDir, "meal_photos").deleteRecursively()
                }
                dao.wipeAll()
                apiKeys.clear()
                selectedDate.value = LocalDate.now()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(e.toUserMessage(), isError = true))
            }
        }
    }

    // ------------------------------------------------------------------ Clé API Gemini

    val apiKey: StateFlow<String> = apiKeys.key

    private val _apiKeyState = MutableStateFlow(ApiKeyUiState())
    val apiKeyState: StateFlow<ApiKeyUiState> = _apiKeyState.asStateFlow()

    fun resetApiKeyState() {
        _apiKeyState.value = ApiKeyUiState()
    }

    /** Vérifie la clé auprès de Google puis l'enregistre ; [force] saute la vérification. */
    fun saveApiKey(raw: String, force: Boolean, onSaved: () -> Unit = {}) {
        if (_apiKeyState.value.isChecking) return
        val key = ApiKeyStore.clean(raw)
        viewModelScope.launch {
            _apiKeyState.value = ApiKeyUiState(isChecking = true)
            when (if (force) ApiKeyCheck.VALID else gemini.checkKey(key)) {
                ApiKeyCheck.VALID -> {
                    apiKeys.save(key)
                    resetApiKeyState()
                    onSaved()
                }
                ApiKeyCheck.REFUSED -> _apiKeyState.value = ApiKeyUiState(
                    error = "Google refuse cette clé. Vérifie que tu l'as copiée en entier, ou crées-en une nouvelle."
                )
                ApiKeyCheck.UNVERIFIED -> _apiKeyState.value = ApiKeyUiState(
                    error = "Impossible de vérifier la clé pour l'instant. Vérifie ta connexion et réessaie.",
                    canForce = true
                )
            }
        }
    }

    // ------------------------------------------------------------------ Progression corporelle

    /**
     * Ajoute une mesure (poids obligatoire, taille et composition facultatives) et met à jour le
     * profil : les cibles sont recalculées avec les nouvelles valeurs.
     */
    fun addMeasurement(
        poidsKg: Double,
        tailleCm: Int,
        masseGrassePct: Double?,
        masseMusculaireKg: Double?,
        eauPct: Double?,
        date: LocalDate = LocalDate.now()
    ) {
        viewModelScope.launch {
            try {
                if (poidsKg !in NutritionCalculator.POIDS_RANGE) throw UserFacingException("Poids invalide.")
                if (tailleCm !in NutritionCalculator.TAILLE_RANGE) throw UserFacingException("Taille invalide.")
                if (masseGrassePct != null && masseGrassePct !in NutritionCalculator.MASSE_GRASSE_RANGE) {
                    throw UserFacingException("Masse grasse invalide (entre 3 et 70 %).")
                }
                if (eauPct != null && eauPct !in NutritionCalculator.EAU_RANGE) {
                    throw UserFacingException("Taux d'eau invalide (entre 30 et 80 %).")
                }
                if (masseMusculaireKg != null && (masseMusculaireKg <= 0 || masseMusculaireKg >= poidsKg)) {
                    throw UserFacingException("Masse musculaire invalide.")
                }
                val ts = if (date == LocalDate.now()) System.currentTimeMillis()
                else date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                dao.insertMeasurement(
                    BodyMeasurementEntity(
                        timestamp = ts,
                        dateJour = DateUtils.toStorage(date),
                        poidsKg = poidsKg,
                        tailleCm = tailleCm,
                        masseGrassePct = masseGrassePct,
                        masseMusculaireKg = masseMusculaireKg,
                        eauPct = eauPct
                    )
                )
                syncUserWithLatestMeasurement()
                _events.send(UiEvent.ShowMessage("Mesure enregistrée · ${"%.1f".format(poidsKg)} kg"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(e.toUserMessage(), isError = true))
            }
        }
    }

    fun deleteMeasurement(measurement: BodyMeasurementEntity) {
        viewModelScope.launch {
            dao.deleteMeasurement(measurement)
            syncUserWithLatestMeasurement()
            _events.send(UiEvent.ShowMessage("Mesure supprimée"))
        }
    }

    /** Le profil reflète toujours la mesure la plus récente (cibles recalculées). */
    private suspend fun syncUserWithLatestMeasurement() {
        val user = dao.getUser() ?: return
        val latest = dao.getLatestMeasurement() ?: return
        dao.upsertUser(
            recomputeTargets(
                user.copy(
                    poidsKg = latest.poidsKg,
                    tailleCm = latest.tailleCm,
                    masseGrassePct = latest.masseGrassePct,
                    masseMusculaireKg = latest.masseMusculaireKg,
                    eauPct = latest.eauPct
                )
            )
        )
    }

    // ------------------------------------------------------------------ Activités physiques

    private val _activityForm = MutableStateFlow(ActivityFormState())
    val activityForm: StateFlow<ActivityFormState> = _activityForm.asStateFlow()
    private var estimateJob: Job? = null

    fun openAddActivity() {
        if (selectedDate.value.isAfter(now.value.toLocalDate())) return
        _activityForm.value = ActivityFormState(visible = true)
    }

    fun openEditActivity(activity: ActivityEntity) {
        _activityForm.value = ActivityFormState(
            visible = true,
            editingId = activity.id,
            sport = activity.sport,
            description = activity.description.orEmpty(),
            dureeMin = activity.dureeMin,
            intensite = activity.intensite,
            caloriesText = activity.calories.toString(),
            estimatedCalories = activity.caloriesEstimees,
            estimatedName = activity.nom,
            source = activity.source,
            manualEntry = activity.source == CaloriesSource.MANUEL
        )
    }

    fun dismissActivity() {
        estimateJob?.cancel()
        _activityForm.value = ActivityFormState()
    }

    /** Toute modification des paramètres rend l'estimation obsolète (sauf saisie manuelle). */
    private fun updateActivityParams(transform: (ActivityFormState) -> ActivityFormState) {
        estimateJob?.cancel()
        _activityForm.update { current ->
            val next = transform(current).copy(isEstimating = false, errorMessage = null, infoMessage = null)
            if (next.manualEntry) next
            else next.copy(estimatedCalories = null, estimatedName = null, caloriesText = "", source = null)
        }
    }

    fun setActivitySport(sport: SportType) = updateActivityParams { it.copy(sport = sport) }
    fun setActivityDescription(text: String) = updateActivityParams { it.copy(description = text.take(200)) }
    fun setActivityDuration(minutes: Int) = updateActivityParams { it.copy(dureeMin = minutes.coerceIn(1, 600)) }
    fun setActivityIntensity(intensite: Intensite) = updateActivityParams { it.copy(intensite = intensite) }

    fun onActivityCaloriesChanged(text: String) {
        val digits = text.filter { it.isDigit() }.take(4)
        _activityForm.update { form ->
            val manual = form.estimatedCalories == null || digits.toIntOrNull() != form.estimatedCalories
            form.copy(
                caloriesText = digits,
                source = if (manual) CaloriesSource.MANUEL else form.source,
                errorMessage = null
            )
        }
    }

    fun enableManualActivityEntry() {
        _activityForm.update { it.copy(manualEntry = true, errorMessage = null) }
    }

    /** Estimation IA ; en cas d'échec, repli sur l'estimation hors-ligne par METs. */
    fun estimateActivityCalories() {
        val form = _activityForm.value
        val sport = form.sport ?: return
        if (!form.canEstimate) return
        estimateJob?.cancel()
        estimateJob = viewModelScope.launch {
            _activityForm.update { it.copy(isEstimating = true, errorMessage = null, infoMessage = null) }
            val user = dao.getUser()
            val poids = user?.poidsKg ?: 70.0
            try {
                val estimate = gemini.estimateActivity(
                    ActivityEstimateRequest(
                        sportLabel = sport.label,
                        description = form.description,
                        dureeMin = form.dureeMin,
                        intensiteLabel = "${form.intensite.label} (${form.intensite.description})",
                        sexeLabel = user?.sexe?.label ?: "Non précisé",
                        age = user?.age ?: 30,
                        poidsKg = poids,
                        tailleCm = user?.tailleCm ?: 170,
                        masseGrassePct = user?.masseGrassePct,
                        masseMusculaireKg = user?.masseMusculaireKg
                    )
                )
                _activityForm.update {
                    it.copy(
                        isEstimating = false,
                        estimatedCalories = estimate.calories,
                        estimatedName = estimate.nom,
                        caloriesText = estimate.calories.toString(),
                        source = CaloriesSource.IA,
                        manualEntry = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallback = NutritionCalculator.estimateActivityKcal(sport, form.intensite, form.dureeMin, poids)
                _activityForm.update {
                    it.copy(
                        isEstimating = false,
                        estimatedCalories = fallback,
                        estimatedName = null,
                        caloriesText = fallback.toString(),
                        source = CaloriesSource.MET,
                        infoMessage = "IA indisponible (${e.toUserMessage().trimEnd('.')}). Estimation hors-ligne utilisée, tu peux l'ajuster."
                    )
                }
            }
        }
    }

    fun saveActivity() {
        val form = _activityForm.value
        val sport = form.sport ?: return
        val calories = form.calories ?: run {
            _activityForm.update { it.copy(errorMessage = "Indique un nombre de calories entre 1 et 5000.") }
            return
        }
        viewModelScope.launch {
            try {
                val nom = form.estimatedName?.takeIf { form.source == CaloriesSource.IA }
                    ?: if (sport == SportType.AUTRE) form.description.trim().take(40).ifBlank { sport.label } else sport.label
                val entity = ActivityEntity(
                    id = form.editingId ?: 0,
                    timestamp = System.currentTimeMillis(),
                    dateJour = DateUtils.toStorage(selectedDate.value),
                    nom = nom.replaceFirstChar { it.uppercaseChar() },
                    sport = sport,
                    dureeMin = form.dureeMin,
                    intensite = form.intensite,
                    calories = calories,
                    caloriesEstimees = form.estimatedCalories ?: calories,
                    source = form.source ?: CaloriesSource.MANUEL,
                    description = form.description.trim().ifBlank { null }
                )
                if (form.editingId != null) dao.updateActivity(entity) else dao.insertActivity(entity)
                _activityForm.value = ActivityFormState()
                _events.send(UiEvent.ShowMessage("${entity.nom} · +$calories kcal dépensées 💪"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _activityForm.update { it.copy(errorMessage = e.toUserMessage()) }
            }
        }
    }

    fun deleteActivity(activity: ActivityEntity) {
        viewModelScope.launch {
            dao.deleteActivity(activity)
            if (_activityForm.value.editingId == activity.id) _activityForm.value = ActivityFormState()
            _events.send(UiEvent.ShowMessage("${activity.nom} supprimée"))
        }
    }

    // ------------------------------------------------------------------ Navigation dans les jours

    fun selectDate(date: LocalDate) {
        if (!date.isAfter(now.value.toLocalDate())) selectedDate.value = date
    }

    fun showPreviousWeek() {
        selectedDate.update { it.minusWeeks(1) }
    }

    fun showNextWeek() {
        val today = now.value.toLocalDate()
        selectedDate.update { current ->
            val next = current.plusWeeks(1)
            if (next.isAfter(today)) today else next
        }
    }

    fun goToToday() {
        selectedDate.value = now.value.toLocalDate()
    }

    // ------------------------------------------------------------------ Modale d'ajout

    /**
     * Saisie non terminée (texte, photo, précisions, résultat non validé) conservée quand la
     * modale est fermée par erreur (glissement vers le bas, retour…), pour pouvoir la reprendre.
     * La photo et la note vocale restent en mémoire ; le texte est aussi sauvegardé sur l'appareil.
     */
    private var draft: StoredDraft? = null
    private val draftStore by lazy { DraftStore(appContext) }

    fun openAddMeal(type: MealType) {
        if (selectedDate.value.isAfter(now.value.toLocalDate())) return
        if (draft == null) draft = draftStore.load()
        _addMealState.value = AddMealUiState(selectedMealType = type, draftPreview = draft?.preview())
    }

    /** Ferme la modale : annule l'analyse / l'enregistrement et garde la saisie en brouillon. */
    fun dismissAddMeal() {
        analysisJob?.cancel()
        analysisJob = null
        photoPrepJob?.cancel()
        photoPrepJob = null
        stopRecordingTicker()
        recorder.cancel()
        ImageUtils.clearCaptureTemp(appContext)

        val s = _addMealState.value
        val hasContent = s.text.isNotBlank() || s.photoNote.isNotBlank() || pendingPhoto != null || s.review != null
        if (s.selectedMealType != null && hasContent) {
            val mode = when {
                s.review != null -> AddMode.RESULT
                s.mode == AddMode.PHOTO && pendingPhoto == null -> AddMode.CHOIX
                s.mode == AddMode.VOCAL -> AddMode.CHOIX
                else -> s.mode
            }
            val stored = StoredDraft(
                mode = mode,
                text = s.text,
                photoNote = s.photoNote,
                photoVoiceDurationMs = if (photoVoiceFile?.exists() == true) s.photoVoiceDurationMs else 0L,
                review = s.review,
                reviewFromMode = s.reviewFromMode,
                createdAt = System.currentTimeMillis()
            )
            draft = stored
            draftStore.save(stored)
        } else if (draft == null) {
            discardPhotoDetails()
        }
        _addMealState.value = AddMealUiState()
    }

    /** Reprend la saisie conservée en brouillon. */
    fun restoreDraft() {
        val d = draft ?: return
        val photo = pendingPhoto
        val photoLost = (d.mode == AddMode.PHOTO || d.reviewFromMode == AddMode.PHOTO) && photo == null
        val mode = if (d.mode == AddMode.PHOTO && photo == null) AddMode.CHOIX else d.mode
        _addMealState.update {
            it.copy(
                mode = mode,
                text = d.text,
                photoNote = d.photoNote,
                photoPreview = photo,
                photoVoiceDurationMs = if (photoVoiceFile?.exists() == true) d.photoVoiceDurationMs else 0L,
                review = d.review,
                reviewFromMode = if (photoLost && d.reviewFromMode == AddMode.PHOTO) AddMode.CHOIX else d.reviewFromMode,
                reviewPhoto = if (d.reviewFromMode == AddMode.PHOTO) photo else null,
                isEditingReview = false,
                draftPreview = null,
                errorMessage = if (photoLost && d.mode == AddMode.PHOTO) "La photo n'a pas pu être conservée, reprends-la." else null
            )
        }
        draft = null
        draftStore.clear()
    }

    /** Abandonne le brouillon (photo et note vocale comprises). */
    fun discardDraft() {
        draft = null
        draftStore.clear()
        discardPhotoDetails()
        _addMealState.update { it.copy(draftPreview = null) }
    }

    /** Une nouvelle saisie commence alors qu'un brouillon était proposé : il est abandonné. */
    private fun dropDraftIfStartingNew() {
        if (draft != null && _addMealState.value.draftPreview != null) discardDraft()
    }

    fun setAddMode(mode: AddMode) {
        val current = _addMealState.value
        if (current.isAnalyzing) return
        if (mode != AddMode.CHOIX) dropDraftIfStartingNew()
        if (current.isRecording && mode != current.mode) cancelRecording()
        // Quitter la duplication abandonne le repas recopié (et sa photo).
        if (current.mode == AddMode.DUPLIQUER && mode != AddMode.DUPLIQUER) {
            discardPhotoDetails()
            _addMealState.update { it.copy(duplicate = DuplicateState()) }
        }
        // Quitter l'étape photo (retour) abandonne la photo et ses précisions.
        if (current.mode == AddMode.PHOTO && mode != AddMode.PHOTO) {
            photoPrepJob?.cancel()
            discardPhotoDetails()
            _addMealState.update {
                it.copy(photoPreview = null, isPreparingPhoto = false, photoNote = "", photoVoiceDurationMs = 0L)
            }
        }
        _addMealState.update { it.copy(mode = mode, errorMessage = null, permissionDenied = false) }
    }

    fun onTextChanged(value: String) {
        _addMealState.update { it.copy(text = value, errorMessage = null, permissionDenied = false) }
    }

    fun clearAddMealError() {
        _addMealState.update { it.copy(errorMessage = null, permissionDenied = false) }
    }

    /** Signalé par l'UI quand une permission (caméra / micro) est refusée. */
    fun onPermissionDenied(message: String) {
        _addMealState.update { it.copy(errorMessage = message, permissionDenied = true) }
        _events.trySend(UiEvent.ShowMessage(message, isError = true))
    }

    // ---- Texte

    fun analyzeText() {
        val text = _addMealState.value.text.trim()
        if (text.length < 3) {
            _addMealState.update { it.copy(errorMessage = "Décris ton repas en quelques mots (ex. : 2 œufs au plat et une tranche de pain complet).") }
            return
        }
        runAnalysis("Analyse de ta description…", AddMode.TEXTE) { gemini.analyzeText(text) }
    }

    // ---- Duplication d'un repas déjà noté (copie exacte, sans appel à l'IA)

    /** Repas recopié en attente de validation (pour reprendre son texte saisi). */
    private var duplicateSource: MealEntity? = null

    /** Ouvre la duplication : liste des jours récents ayant des repas. */
    fun openDuplicate() {
        setAddMode(AddMode.DUPLIQUER)
        loadDuplicateDays()
    }

    private fun loadDuplicateDays() {
        _addMealState.update { it.copy(duplicate = DuplicateState(isLoading = true)) }
        viewModelScope.launch {
            val today = LocalDate.now()
            val days = try {
                dao.getDaysWithMeals(
                    DateUtils.toStorage(today.minusDays(DUPLICATE_DAYS_BACK)),
                    DateUtils.toStorage(today)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _addMealState.update { it.copy(errorMessage = "Impossible de lire l'historique : ${e.toUserMessage()}") }
                emptyList()
            }
            _addMealState.update { it.copy(duplicate = DuplicateState(days = days)) }
        }
    }

    /** Étape 2 : les repas du jour choisi. */
    fun selectDuplicateDay(day: LocalDate) {
        _addMealState.update { it.copy(duplicate = it.duplicate.copy(day = day, meals = emptyList(), isLoading = true)) }
        viewModelScope.launch {
            val meals = try {
                dao.getMealsForDay(DateUtils.toStorage(day)).sortedWith(compareBy({ it.momentRepas.ordinal }, { it.timestamp }))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _addMealState.update { it.copy(errorMessage = "Impossible de lire les repas : ${e.toUserMessage()}") }
                emptyList()
            }
            _addMealState.update {
                if (it.duplicate.day != day) it else it.copy(duplicate = it.duplicate.copy(meals = meals, isLoading = false))
            }
        }
    }

    fun backToDuplicateDays() {
        _addMealState.update { it.copy(duplicate = it.duplicate.copy(day = null, meals = emptyList(), isLoading = false)) }
    }

    /** Recopie le repas choisi dans l'étape de validation (modifiable au crayon avant l'ajout). */
    fun duplicateMeal(meal: MealEntity) {
        if (_addMealState.value.selectedMealType == null) return
        viewModelScope.launch {
            // La photo est recopiée elle aussi quand elle existe encore.
            val photo = meal.photoUri?.let { uri ->
                try {
                    ImageUtils.loadScaledBitmap(appContext, Uri.parse(uri))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            pendingPhoto = photo
            pendingPhotoFromGallery = false
            pendingGalleryMediaUri = null
            duplicateSource = meal
            _addMealState.update {
                it.copy(
                    mode = AddMode.RESULT,
                    review = MealReview.from(meal),
                    reviewFromMode = AddMode.DUPLIQUER,
                    reviewPhoto = photo,
                    isEditingReview = false,
                    errorMessage = null,
                    duplicate = it.duplicate.copy(sourceName = meal.nom)
                )
            }
        }
    }

    // ---- Photo (caméra ou galerie) → aperçu + précisions facultatives → analyse

    /** Photo prête (réduite à 1024 px), en attente des éventuelles précisions puis de la validation. */
    private var pendingPhoto: Bitmap? = null
    /** Précision vocale jointe à la photo, envoyée avec elle à Gemini. */
    private var photoVoiceFile: File? = null
    private var photoPrepJob: Job? = null
    /** La photo en attente vient de la galerie (copie à effacer le lendemain). */
    private var pendingPhotoFromGallery = false
    /** URI MediaStore de l'original dans la galerie (pour la corbeille le lendemain). */
    private var pendingGalleryMediaUri: Uri? = null

    /** Appelé quand l'appareil photo ou la galerie renvoie une image : ouvre l'étape des précisions. */
    fun onPhotoSelected(uri: Uri, fromGallery: Boolean) {
        if (_addMealState.value.selectedMealType == null) return
        dropDraftIfStartingNew()
        photoPrepJob?.cancel()
        discardPhotoDetails()
        pendingPhotoFromGallery = fromGallery
        pendingGalleryMediaUri = if (fromGallery) ImageUtils.toMediaStoreUri(uri) else null
        _addMealState.update {
            it.copy(
                mode = AddMode.PHOTO,
                isPreparingPhoto = true,
                photoPreview = null,
                photoNote = "",
                photoVoiceDurationMs = 0L,
                errorMessage = null,
                permissionDenied = false
            )
        }
        photoPrepJob = viewModelScope.launch {
            try {
                val bitmap = ImageUtils.loadScaledBitmap(appContext, uri)
                pendingPhoto = bitmap
                _addMealState.update { it.copy(isPreparingPhoto = false, photoPreview = bitmap) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.toUserMessage()
                _addMealState.update { it.copy(mode = AddMode.CHOIX, isPreparingPhoto = false, errorMessage = msg) }
                _events.send(UiEvent.ShowMessage(msg, isError = true))
            } finally {
                // L'image est en mémoire : le fichier pleine résolution de la caméra n'est plus utile.
                ImageUtils.clearCaptureTemp(appContext)
            }
        }
    }

    fun onPhotoNoteChanged(value: String) {
        _addMealState.update { it.copy(photoNote = value.take(300), errorMessage = null, permissionDenied = false) }
    }

    fun removePhotoVoice() {
        photoVoiceFile?.delete()
        photoVoiceFile = null
        _addMealState.update { it.copy(photoVoiceDurationMs = 0L) }
    }

    /**
     * Lance l'analyse de la photo. Si l'utilisateur a ajouté une précision écrite et/ou vocale,
     * elle est envoyée avec la photo ; sinon c'est le "Passer" : photo seule.
     */
    fun analyzePendingPhoto() {
        val state = _addMealState.value
        if (state.isRecording || state.isPreparingPhoto) return
        val bitmap = pendingPhoto ?: run {
            _addMealState.update { it.copy(mode = AddMode.CHOIX, errorMessage = "Photo introuvable, reprends-en une.") }
            return
        }
        val note = state.photoNote.trim().ifBlank { null }
        val voice = photoVoiceFile
        val label = if (note != null || voice != null) "Analyse de la photo et de tes précisions…" else "Analyse de la photo…"

        runAnalysis(label, AddMode.PHOTO) {
            val jpeg = ImageUtils.toJpegBytes(bitmap)
            val audio = voice?.takeIf { it.exists() }?.let { recorder.readBytes(it) }
            gemini.analyzeImage(jpeg, note, audio, AudioRecorderHelper.MIME_TYPE)
        }
    }

    /** Oublie la photo en attente et sa précision vocale. */
    private fun discardPhotoDetails() {
        duplicateSource = null
        pendingPhoto = null
        pendingPhotoFromGallery = false
        pendingGalleryMediaUri = null
        photoVoiceFile?.delete()
        photoVoiceFile = null
    }

    // ---- Vocal

    fun startRecording() {
        val state = _addMealState.value
        if (state.isRecording || state.isAnalyzing) return
        try {
            recorder.start(onMaxDurationReached = { stopRecordingAndAnalyze() })
            _addMealState.update {
                it.copy(isRecording = true, recordingElapsedMs = 0L, amplitude = 0f, errorMessage = null, permissionDenied = false)
            }
            startRecordingTicker()
        } catch (e: Exception) {
            val msg = e.toUserMessage()
            _addMealState.update { it.copy(isRecording = false, errorMessage = msg) }
            _events.trySend(UiEvent.ShowMessage(msg, isError = true))
        }
    }

    fun stopRecordingAndAnalyze() {
        if (!_addMealState.value.isRecording) return
        stopRecordingTicker()
        val duration = recorder.elapsedMs.coerceAtMost(AudioRecorderHelper.MAX_DURATION_MS.toLong())
        val file = try {
            recorder.stop()
        } catch (e: Exception) {
            val msg = e.toUserMessage()
            _addMealState.update { it.copy(isRecording = false, amplitude = 0f, errorMessage = msg) }
            _events.trySend(UiEvent.ShowMessage(msg, isError = true))
            return
        }
        // Étape photo : la précision vocale est jointe, l'analyse attend la validation.
        if (_addMealState.value.mode == AddMode.PHOTO) {
            photoVoiceFile?.takeIf { it != file }?.delete()
            photoVoiceFile = file
            _addMealState.update { it.copy(isRecording = false, amplitude = 0f, photoVoiceDurationMs = duration) }
            return
        }

        _addMealState.update { it.copy(isRecording = false, amplitude = 0f) }

        runAnalysis("Écoute de ton message…", AddMode.VOCAL) {
            try {
                gemini.analyzeAudio(recorder.readBytes(file), AudioRecorderHelper.MIME_TYPE)
            } finally {
                file.delete()
            }
        }
    }

    fun cancelRecording() {
        stopRecordingTicker()
        recorder.cancel()
        _addMealState.update { it.copy(isRecording = false, recordingElapsedMs = 0L, amplitude = 0f) }
    }

    private fun startRecordingTicker() {
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            var smoothed = 0f
            while (isActive && recorder.isRecording) {
                val level = recorder.currentAmplitude()
                // Lissage : montée rapide, descente douce.
                smoothed = if (level > smoothed) level else smoothed * 0.85f + level * 0.15f
                _addMealState.update {
                    it.copy(recordingElapsedMs = recorder.elapsedMs, amplitude = smoothed)
                }
                delay(80)
            }
        }
    }

    private fun stopRecordingTicker() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
    }

    // ---- Analyse → étape de validation (modifiable au crayon) → Room

    /** Analyse IA ; le résultat n'est PAS enregistré tout de suite : il passe par la validation. */
    private fun runAnalysis(label: String, fromMode: AddMode, block: suspend () -> NutritionResult) {
        if (_addMealState.value.selectedMealType == null) return
        if (_addMealState.value.isAnalyzing) return

        analysisJob = viewModelScope.launch {
            _addMealState.update {
                it.copy(isAnalyzing = true, analyzingLabel = label, errorMessage = null, permissionDenied = false)
            }
            try {
                val result = block()
                _addMealState.update {
                    it.copy(
                        isAnalyzing = false,
                        analyzingLabel = "",
                        mode = AddMode.RESULT,
                        review = MealReview.from(result),
                        reviewFromMode = fromMode,
                        reviewPhoto = if (fromMode == AddMode.PHOTO) pendingPhoto else null,
                        isEditingReview = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.toUserMessage()
                _addMealState.update { it.copy(isAnalyzing = false, analyzingLabel = "", errorMessage = msg) }
                _events.send(UiEvent.ShowMessage(msg, isError = true))
            } finally {
                analysisJob = null
            }
        }
    }

    /** Le crayon : bascule tous les champs (nom, kcal, macros) en édition d'un coup. */
    fun toggleReviewEditing() {
        _addMealState.update { it.copy(isEditingReview = !it.isEditingReview, errorMessage = null) }
    }

    fun onReviewChanged(review: MealReview) {
        _addMealState.update { it.copy(review = review, errorMessage = null) }
    }

    /** Recalcule les calories à partir des macros saisies (4 / 4 / 9 kcal par gramme). */
    fun recomputeReviewCalories() {
        _addMealState.update { s ->
            val r = s.review ?: return@update s
            s.copy(review = r.copy(calories = r.macrosKcal().toString()))
        }
    }

    /** Revient à la saisie (texte / photo / vocal) pour relancer une analyse. */
    fun retryFromReview() {
        _addMealState.update {
            it.copy(
                mode = if (it.reviewFromMode == AddMode.RESULT) AddMode.CHOIX else it.reviewFromMode,
                review = null,
                reviewPhoto = null,
                isEditingReview = false,
                photoPreview = if (it.reviewFromMode == AddMode.PHOTO) pendingPhoto else it.photoPreview
            )
        }
        val s = _addMealState.value
        if (s.mode == AddMode.DUPLIQUER) {
            discardPhotoDetails()
            // Après un brouillon repris, la liste des jours n'est plus en mémoire : on la recharge.
            if (s.duplicate.days.isEmpty()) loadDuplicateDays()
        }
    }

    /** Valide le résultat (éventuellement corrigé) et enregistre le repas. */
    fun confirmReview() {
        val s = _addMealState.value
        val type = s.selectedMealType ?: return
        val review = s.review ?: return
        if (!review.isValid()) {
            _addMealState.update {
                it.copy(errorMessage = "Vérifie les valeurs : un nom, des calories (1 à 10 000) et des macros en grammes.", isEditingReview = true)
            }
            return
        }
        viewModelScope.launch {
            var savedPhoto: Uri? = null
            try {
                val settings = dao.getSettings() ?: SettingsEntity()
                val photo = if (s.reviewFromMode == AddMode.PHOTO || s.reviewFromMode == AddMode.DUPLIQUER) pendingPhoto else null
                savedPhoto = photo?.let { ImageUtils.saveMealPhoto(appContext, it) }
                val today = LocalDate.now()
                val fromGallery = photo != null && pendingPhotoFromGallery
                val meal = MealEntity(
                    timestamp = System.currentTimeMillis(),
                    dateJour = DateUtils.toStorage(selectedDate.value),
                    momentRepas = type,
                    nom = review.nom.trim().replaceFirstChar { it.uppercaseChar() }.take(60),
                    calories = review.calories.trim().toInt(),
                    proteines = review.proteines.trim().toInt(),
                    lipides = review.lipides.trim().toInt(),
                    glucides = review.glucides.trim().toInt(),
                    photoUri = savedPhoto?.toString(),
                    photoExpireJour = if (fromGallery && settings.nettoyageGalerie) DateUtils.toStorage(today.plusDays(1)) else null,
                    prompt = when (s.reviewFromMode) {
                        AddMode.TEXTE -> s.text
                        AddMode.PHOTO -> s.photoNote
                        AddMode.DUPLIQUER -> duplicateSource?.prompt.orEmpty()
                        else -> ""
                    }.trim().ifBlank { null }
                )
                dao.insertMeal(meal)
                NotificationHelper.dismissMealReminder(appContext, type, DateUtils.fromStorage(meal.dateJour))
                val mediaUri = pendingGalleryMediaUri
                if (fromGallery && settings.nettoyageGalerie && mediaUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    dao.insertGalleryCleanup(GalleryCleanupEntity(mediaUri.toString(), DateUtils.toStorage(today)))
                }
                draft = null
                draftStore.clear()
                discardPhotoDetails()
                _addMealState.value = AddMealUiState()
                val verb = if (s.reviewFromMode == AddMode.DUPLIQUER) "dupliqué" else "ajouté"
                _events.send(UiEvent.ShowMessage("${meal.nom} $verb · ${meal.calories} kcal"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                savedPhoto?.let { ImageUtils.deleteMealPhoto(appContext, it.toString()) }
                _addMealState.update { it.copy(errorMessage = "Impossible d'enregistrer le repas : ${e.toUserMessage()}") }
            }
        }
    }

    // ---- Nettoyage des photos venant de la galerie

    /** Originaux de la galerie à proposer de mettre à la corbeille (utilisés avant aujourd'hui). */
    val dueGalleryCleanup: StateFlow<List<GalleryCleanupEntity>> = now
        .map { it.toLocalDate() }
        .distinctUntilChanged()
        .flatMapLatest { day -> dao.observeDueGalleryCleanup(DateUtils.toStorage(day)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** La demande de corbeille a été traitée (acceptée ou refusée) : on ne la repropose pas. */
    fun onGalleryCleanupHandled(items: List<GalleryCleanupEntity>, trashed: Boolean) {
        viewModelScope.launch {
            dao.deleteGalleryCleanup(items.map { it.uri })
            if (trashed) {
                _events.send(UiEvent.ShowMessage("${items.size} photo${if (items.size > 1) "s" else ""} de repas mise${if (items.size > 1) "s" else ""} à la corbeille 🧹"))
            }
        }
    }

    fun setGalleryCleanup(enabled: Boolean) {
        viewModelScope.launch {
            val current = dao.getSettings() ?: SettingsEntity()
            dao.upsertSettings(current.copy(nettoyageGalerie = enabled))
            if (!enabled) dao.deleteAllGalleryCleanup()
        }
    }

    /** Efface les copies locales des photos de galerie arrivées à échéance (le lendemain). */
    private fun cleanupExpiredGalleryPhotos() {
        viewModelScope.launch {
            try {
                dao.clearOldPrompts(System.currentTimeMillis() - PROMPT_RETENTION_MS)
                val today = DateUtils.toStorage(LocalDate.now())
                dao.getMealsWithExpiredPhoto(today).forEach { meal ->
                    meal.photoUri?.let { ImageUtils.deleteMealPhoto(appContext, it) }
                    dao.clearMealPhoto(meal.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nettoyage opportuniste : réessayé au prochain lancement.
            }
        }
    }

    /** Modifie les valeurs d'un repas déjà enregistré (crayon de la fiche détail). */
    fun updateMealValues(meal: MealEntity, review: MealReview) {
        if (!review.isValid()) {
            _events.trySend(UiEvent.ShowMessage("Valeurs invalides : vérifie le nom, les calories et les macros.", isError = true))
            return
        }
        viewModelScope.launch {
            dao.updateMeal(
                meal.copy(
                    nom = review.nom.trim().replaceFirstChar { it.uppercaseChar() }.take(60),
                    calories = review.calories.trim().toInt(),
                    proteines = review.proteines.trim().toInt(),
                    glucides = review.glucides.trim().toInt(),
                    lipides = review.lipides.trim().toInt()
                )
            )
            _events.send(UiEvent.ShowMessage("${meal.nom} mis à jour"))
        }
    }

    // ------------------------------------------------------------------ Suppression

    fun deleteMeal(meal: MealEntity) {
        viewModelScope.launch {
            try {
                dao.deleteMeal(meal)
                meal.photoUri?.let { ImageUtils.deleteMealPhoto(appContext, it) }
                _events.send(UiEvent.ShowMessage("${meal.nom} supprimé"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(e.toUserMessage(), isError = true))
            }
        }
    }

    /** Déplace un repas vers un autre moment de la journée (ex. goûter → dîner). */
    fun moveMeal(meal: MealEntity, type: MealType) {
        if (meal.momentRepas == type) return
        viewModelScope.launch {
            try {
                dao.updateMeal(meal.copy(momentRepas = type))
                NotificationHelper.dismissMealReminder(appContext, type, DateUtils.fromStorage(meal.dateJour))
                _events.send(UiEvent.ShowMessage("${meal.nom} déplacé vers ${type.label.lowercase()}"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(e.toUserMessage(), isError = true))
            }
        }
    }

    override fun onCleared() {
        recorder.cancel()
        discardPhotoDetails()
        super.onCleared()
    }

    companion object {
        /** Les textes saisis pour l'analyse sont gardés 7 jours, pour ne pas encombrer le téléphone. */
        const val PROMPT_RETENTION_DAYS = 7
        /** Jours d'historique proposés pour la duplication d'un repas. */
        private const val DUPLICATE_DAYS_BACK = 60L
        private const val PROMPT_RETENTION_MS = PROMPT_RETENTION_DAYS * 24L * 60 * 60 * 1000

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as KcalApp
                MainViewModel(
                    appContext = app,
                    dao = app.database.appDao(),
                    gemini = app.geminiService,
                    recorder = AudioRecorderHelper(app),
                    apiKeys = app.apiKeyStore
                )
            }
        }
    }
}
