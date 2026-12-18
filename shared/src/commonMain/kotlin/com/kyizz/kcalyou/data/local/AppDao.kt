package com.kyizz.kcalyou.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // ---------------------------------------------------------------- Utilisateur

    /** Profil observé en continu (null tant que l'onboarding n'a pas été validé). */
    @Query("SELECT * FROM user WHERE id = ${UserEntity.SINGLE_USER_ID} LIMIT 1")
    fun observeUser(): Flow<UserEntity?>

    @Query("SELECT * FROM user WHERE id = ${UserEntity.SINGLE_USER_ID} LIMIT 1")
    suspend fun getUser(): UserEntity?

    @Upsert
    suspend fun upsertUser(user: UserEntity)

    @Query("UPDATE user SET tuto_termine = :termine WHERE id = ${UserEntity.SINGLE_USER_ID}")
    suspend fun setTutoTermine(termine: Boolean)

    // ---------------------------------------------------------------- Repas

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(meal: MealEntity): Long

    @Delete
    suspend fun deleteMeal(meal: MealEntity)

    @Update
    suspend fun updateMeal(meal: MealEntity)

    /** Jours ayant au moins un repas sur [debut, fin], du plus récent au plus ancien (duplication). */
    @Query(
        """
        SELECT date_jour, COUNT(*) AS nb, COALESCE(SUM(calories), 0) AS calories
        FROM meals
        WHERE date_jour BETWEEN :debut AND :fin
        GROUP BY date_jour
        ORDER BY date_jour DESC
        """
    )
    suspend fun getDaysWithMeals(debut: String, fin: String): List<MealDayCount>

    @Query("SELECT * FROM meals WHERE date_jour = :dateJour ORDER BY timestamp ASC")
    suspend fun getMealsForDay(dateJour: String): List<MealEntity>

    /** Efface les textes saisis des repas ajoutés avant [avantMillis] (gardés 7 jours). */
    @Query("UPDATE meals SET prompt = NULL WHERE prompt IS NOT NULL AND timestamp < :avantMillis")
    suspend fun clearOldPrompts(avantMillis: Long)

    @Query("SELECT * FROM meals WHERE id = :id LIMIT 1")
    suspend fun getMealById(id: Long): MealEntity?

    /** Tous les repas d'un jour donné (yyyy-MM-dd), du plus ancien au plus récent. */
    @Query("SELECT * FROM meals WHERE date_jour = :dateJour ORDER BY timestamp ASC")
    fun observeMealsForDay(dateJour: String): Flow<List<MealEntity>>

    /**
     * Totaux par jour sur une plage inclusive [debut, fin] (format yyyy-MM-dd, comparable
     * lexicographiquement). Les jours sans repas n'apparaissent pas dans le résultat.
     */
    @Query(
        """
        SELECT date_jour,
               COALESCE(SUM(calories), 0)  AS calories,
               COALESCE(SUM(proteines), 0) AS proteines,
               COALESCE(SUM(lipides), 0)   AS lipides,
               COALESCE(SUM(glucides), 0)  AS glucides
        FROM meals
        WHERE date_jour BETWEEN :debut AND :fin
        GROUP BY date_jour
        ORDER BY date_jour ASC
        """
    )
    fun observeDailyTotals(debut: String, fin: String): Flow<List<DailyTotals>>

    @Query("SELECT COUNT(*) FROM meals WHERE date_jour = :dateJour AND moment_repas = :type")
    suspend fun countMeals(dateJour: String, type: MealType): Int

    /** Dernier jour où un repas a été noté (null si aucun). */
    @Query("SELECT MAX(date_jour) FROM meals")
    fun observeLastMealDay(): Flow<String?>

    /** Repas dont la copie de photo (venant de la galerie) doit être effacée. */
    @Query("SELECT * FROM meals WHERE photo_expire_jour IS NOT NULL AND photo_expire_jour <= :today")
    suspend fun getMealsWithExpiredPhoto(today: String): List<MealEntity>

    @Query("UPDATE meals SET photo_uri = NULL, photo_expire_jour = NULL WHERE id = :id")
    suspend fun clearMealPhoto(id: Long)

    // ---------------------------------------------------------------- Nettoyage de la galerie

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGalleryCleanup(item: GalleryCleanupEntity)

    /** Originaux à proposer de mettre à la corbeille (utilisés avant aujourd'hui). */
    @Query("SELECT * FROM gallery_cleanup WHERE date_jour < :today")
    fun observeDueGalleryCleanup(today: String): Flow<List<GalleryCleanupEntity>>

    @Query("DELETE FROM gallery_cleanup WHERE uri IN (:uris)")
    suspend fun deleteGalleryCleanup(uris: List<String>)

    @Query("DELETE FROM gallery_cleanup")
    suspend fun deleteAllGalleryCleanup()

    // ---------------------------------------------------------------- Activités physiques

    @Query("SELECT * FROM activities WHERE date_jour = :dateJour ORDER BY timestamp ASC")
    fun observeActivitiesForDay(dateJour: String): Flow<List<ActivityEntity>>

    @Query(
        """
        SELECT date_jour, COALESCE(SUM(calories), 0) AS calories
        FROM activities
        WHERE date_jour BETWEEN :debut AND :fin
        GROUP BY date_jour
        """
    )
    fun observeDailyActivityTotals(debut: String, fin: String): Flow<List<DailyActivityTotal>>

    @Insert
    suspend fun insertActivity(activity: ActivityEntity): Long

    @Update
    suspend fun updateActivity(activity: ActivityEntity)

    @Delete
    suspend fun deleteActivity(activity: ActivityEntity)

    // ---------------------------------------------------------------- Mesures corporelles

    @Query("SELECT * FROM body_measurements ORDER BY timestamp ASC")
    fun observeMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Insert
    suspend fun insertMeasurement(measurement: BodyMeasurementEntity): Long

    @Delete
    suspend fun deleteMeasurement(measurement: BodyMeasurementEntity)

    @Query("SELECT * FROM body_measurements ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestMeasurement(): BodyMeasurementEntity?

    // ---------------------------------------------------------------- Rappels

    @Query("SELECT * FROM reminders")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun getReminders(): List<ReminderEntity>

    @Upsert
    suspend fun upsertReminders(reminders: List<ReminderEntity>)

    // ---------------------------------------------------------------- Réglages

    @Query("SELECT * FROM settings WHERE id = ${SettingsEntity.SINGLE_ID} LIMIT 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = ${SettingsEntity.SINGLE_ID} LIMIT 1")
    suspend fun getSettings(): SettingsEntity?

    @Upsert
    suspend fun upsertSettings(settings: SettingsEntity)

    // ---------------------------------------------------------------- Effacement complet

    @Query("DELETE FROM meals")
    suspend fun deleteAllMeals()

    @Query("DELETE FROM activities")
    suspend fun deleteAllActivities()

    @Query("DELETE FROM body_measurements")
    suspend fun deleteAllMeasurements()

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()

    @Query("DELETE FROM settings")
    suspend fun deleteSettings()

    @Query("DELETE FROM user")
    suspend fun deleteUser()

    /** Remet l'application à zéro (retour au quiz). */
    @Transaction
    suspend fun wipeAll() {
        deleteAllMeals()
        deleteAllActivities()
        deleteAllMeasurements()
        deleteAllReminders()
        deleteSettings()
        deleteAllGalleryCleanup()
        deleteUser()
    }
}
