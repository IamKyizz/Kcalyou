package com.kyizz.kcalyou.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        private const val DATABASE_NAME = "kcalyou.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    // Migrations explicites : l'historique des repas n'est jamais effacé.
                    .addMigrations(*Migrations.ALL)
                    // Seul un retour à une version antérieure de l'app (rétrogradation) réinitialise la base.
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
