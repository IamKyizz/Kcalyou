package com.kyizz.kcalyou.data.local

import androidx.room.Room
import com.kyizz.kcalyou.platform.IosFiles

/** Base Room de l'app iOS, dans le dossier Documents de l'app. */
object IosDatabase {
    val instance: AppDatabase by lazy {
        val path = IosFiles.documentsPath() + "/" + AppDatabase.DATABASE_NAME
        AppDatabase.build(Room.databaseBuilder<AppDatabase>(name = path))
    }
}
