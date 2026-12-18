package com.kyizz.kcalyou.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        UserEntity::class,
        MealEntity::class,
        BodyMeasurementEntity::class,
        ActivityEntity::class,
        ReminderEntity::class,
        SettingsEntity::class,
        GalleryCleanupEntity::class
    ],
    version = 5,
    exportSchema = true
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        const val DATABASE_NAME = "kcalyou.db"

        /**
         * Termine la configuration commune (Android et iOS) : le constructeur, propre à chaque
         * plateforme, fournit l'emplacement du fichier.
         */
        fun build(builder: Builder<AppDatabase>): AppDatabase = builder
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            // Migrations explicites : l'historique des repas n'est jamais effacé.
            .addMigrations(*Migrations.ALL)
            // Seul un retour à une version antérieure de l'app (rétrogradation) réinitialise la base.
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }
}

/** Implémenté par Room (KSP) pour chaque plateforme. */
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
