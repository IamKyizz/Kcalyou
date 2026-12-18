package com.kyizz.kcalyou.data.local

import android.content.Context
import androidx.room.Room

/** Base Room unique de l'app Android (même fichier kcalyou.db qu'avant le passage au multiplateforme). */
object KcalDatabase {

    @Volatile
    private var instance: AppDatabase? = null

    fun get(context: Context): AppDatabase =
        instance ?: synchronized(this) {
            instance ?: run {
                val app = context.applicationContext
                val file = app.getDatabasePath(AppDatabase.DATABASE_NAME)
                AppDatabase.build(Room.databaseBuilder<AppDatabase>(app, file.absolutePath))
                    .also { instance = it }
            }
        }
}
