package com.kyizz.kcalyou.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kyizz.kcalyou.util.WEEK_DAYS
import com.kyizz.kcalyou.util.number
import com.kyizz.kcalyou.util.pad2
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

/** Mesure corporelle datée : sert au suivi de progression (poids, taille, composition). */
@Entity(tableName = "body_measurements")
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long,
    @ColumnInfo(name = "date_jour")
    val dateJour: String,
    @ColumnInfo(name = "poids_kg")
    val poidsKg: Double,
    @ColumnInfo(name = "taille_cm")
    val tailleCm: Int,
    @ColumnInfo(name = "masse_grasse_pct")
    val masseGrassePct: Double? = null,
    @ColumnInfo(name = "masse_musculaire_kg")
    val masseMusculaireKg: Double? = null,
    @ColumnInfo(name = "eau_pct")
    val eauPct: Double? = null
)

/** Origine de l'estimation des calories d'une activité. */
enum class CaloriesSource(val label: String) {
    IA("Estimé par l'IA"),
    MET("Estimation hors-ligne"),
    MANUEL("Saisi par toi")
}

/** Activité physique réalisée un jour donné. */
@Entity(tableName = "activities", indices = [Index(value = ["date_jour"])])
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long,
    @ColumnInfo(name = "date_jour")
    val dateJour: String,
    val nom: String,
    val sport: SportType,
    @ColumnInfo(name = "duree_min")
    val dureeMin: Int,
    val intensite: Intensite,
    /** Calories retenues (éventuellement corrigées par l'utilisateur). */
    val calories: Int,
    /** Calories proposées par l'estimation (IA ou MET), conservées pour référence. */
    @ColumnInfo(name = "calories_estimees")
    val caloriesEstimees: Int,
    val source: CaloriesSource,
    val description: String? = null
)

/** Rappel quotidien pour un moment de repas. */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey
    @ColumnInfo(name = "meal_type")
    val mealType: MealType,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    /** Jours actifs : bit 0 = lundi … bit 6 = dimanche (127 = tous les jours). */
    @ColumnInfo(defaultValue = "127")
    val days: Int = ALL_DAYS,
    /**
     * Heure propre à chaque jour (v4) : 7 valeurs "HH:mm" séparées par des virgules, du lundi au
     * dimanche ; valeur vide = pas de rappel ce jour-là. Vide entièrement = ancien format
     * (même heure [hour]:[minute] pour tous les jours actifs de [days]).
     */
    @ColumnInfo(defaultValue = "")
    val schedule: String = ""
) {
    /** Heure du rappel pour un jour donné, ou null s'il n'y en a pas ce jour-là. */
    fun timeOn(day: DayOfWeek): LocalTime? {
        if (schedule.isBlank()) {
            return if (days and (1 shl (day.number - 1)) != 0) LocalTime(hour, minute) else null
        }
        val value = schedule.split(",").getOrNull(day.number - 1).orEmpty().trim()
        return if (value.isEmpty()) null else runCatching { LocalTime.parse(value) }.getOrNull()
    }

    fun isActiveOn(day: DayOfWeek): Boolean = timeOn(day) != null

    /** Heures des 7 jours (lundi → dimanche). */
    fun weekTimes(): List<LocalTime?> = WEEK_DAYS.map { timeOn(it) }

    /** Fixe (ou retire avec null) l'heure de plusieurs jours ; garde days/hour/minute cohérents. */
    fun withTimes(daysToSet: Collection<DayOfWeek>, time: LocalTime?): ReminderEntity {
        val times = weekTimes().toMutableList()
        daysToSet.forEach { times[it.number - 1] = time }
        return fromTimes(times)
    }

    fun withTime(day: DayOfWeek, time: LocalTime?): ReminderEntity = withTimes(listOf(day), time)

    /** Active / désactive un jour (en reprenant l'heure la plus utilisée). */
    fun toggleDay(day: DayOfWeek): ReminderEntity =
        withTime(day, if (isActiveOn(day)) null else mainTime())

    /** Heure la plus fréquente parmi les jours actifs (ou l'heure par défaut). */
    fun mainTime(): LocalTime =
        weekTimes().filterNotNull().groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            ?: LocalTime(hour, minute)

    private fun fromTimes(times: List<LocalTime?>): ReminderEntity {
        val mask = times.foldIndexed(0) { i, acc, t -> if (t != null) acc or (1 shl i) else acc }
        val first = times.firstOrNull { it != null }
        val main = times.filterNotNull().groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: first
        return copy(
            days = mask,
            hour = main?.hour ?: hour,
            minute = main?.minute ?: minute,
            schedule = times.joinToString(",") { t -> t?.let { "${pad2(it.hour)}:${pad2(it.minute)}" } ?: "" }
        )
    }

    companion object {
        const val ALL_DAYS = 0b1111111
        const val WEEKDAYS = 0b0011111
        const val WEEKEND = 0b1100000

        fun defaults(enabled: Boolean = false): List<ReminderEntity> = listOf(
            ReminderEntity(MealType.PETIT_DEJ, enabled, 8, 0),
            ReminderEntity(MealType.DEJEUNER, enabled, 12, 30),
            ReminderEntity(MealType.GOUTER, enabled, 16, 30),
            ReminderEntity(MealType.DINER, enabled, 19, 30)
        )
    }
}

/** Réglages de l'application (ligne unique). */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey
    val id: Int = SINGLE_ID,
    @ColumnInfo(name = "theme_mode")
    val themeMode: ThemeMode = ThemeMode.SYSTEME,
    @ColumnInfo(name = "couleurs_dynamiques")
    val couleursDynamiques: Boolean = true,
    /** Les calories dépensées en activité augmentent l'objectif du jour (bonus). */
    @ColumnInfo(name = "bonus_activite")
    val bonusActivite: Boolean = true,
    /** Part des calories sportives ajoutée à l'objectif (50, 75 ou 100 %). */
    @ColumnInfo(name = "part_bonus_pct")
    val partBonusPct: Int = 100,
    /** Ne pas envoyer le rappel si un repas est déjà noté pour ce moment. */
    @ColumnInfo(name = "rappels_intelligents")
    val rappelsIntelligents: Boolean = true,
    /** Dernière version dont l'écran "Nouveautés" a été vu (v3). */
    @ColumnInfo(name = "derniere_version_vue", defaultValue = "0")
    val derniereVersionVue: Int = 0,
    /** Le lendemain : effacer la copie des photos de galerie et proposer de mettre l'original à la corbeille. */
    @ColumnInfo(name = "nettoyage_galerie", defaultValue = "1")
    val nettoyageGalerie: Boolean = true
) {
    companion object {
        const val SINGLE_ID = 1
    }
}

/** Photo de la galerie à proposer de mettre à la corbeille le lendemain de son utilisation. */
@Entity(tableName = "gallery_cleanup")
data class GalleryCleanupEntity(
    /** URI MediaStore de l'original (content://media/external/images/media/…). */
    @PrimaryKey
    val uri: String,
    @ColumnInfo(name = "date_jour")
    val dateJour: String
)

/** Calories d'activité cumulées par jour (anneaux de la semaine). */
data class DailyActivityTotal(
    @ColumnInfo(name = "date_jour")
    val dateJour: String,
    val calories: Int
)
