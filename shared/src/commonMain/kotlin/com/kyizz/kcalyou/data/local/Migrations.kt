package com.kyizz.kcalyou.data.local

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Migrations explicites de la base (le SQL correspond exactement aux schémas exportés
 * dans app/schemas). Aucune donnée existante n'est perdue.
 */
object Migrations {

    /**
     * v1 → v2 : composition corporelle et cibles personnalisées dans le profil, nouvelles tables
     * (mesures corporelles, activités physiques, rappels, réglages).
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(connection: SQLiteConnection) {
            // Profil : nouvelles colonnes
            connection.execSQL("ALTER TABLE `user` ADD COLUMN `masse_grasse_pct` REAL")
            connection.execSQL("ALTER TABLE `user` ADD COLUMN `masse_musculaire_kg` REAL")
            connection.execSQL("ALTER TABLE `user` ADD COLUMN `eau_pct` REAL")
            connection.execSQL("ALTER TABLE `user` ADD COLUMN `cibles_personnalisees` INTEGER NOT NULL DEFAULT 0")

            // Mesures corporelles
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `body_measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL, `date_jour` TEXT NOT NULL, `poids_kg` REAL NOT NULL, " +
                    "`taille_cm` INTEGER NOT NULL, `masse_grasse_pct` REAL, `masse_musculaire_kg` REAL, `eau_pct` REAL)"
            )
            // Première mesure = poids/taille actuels du profil (l'historique démarre avec l'existant).
            connection.execSQL(
                "INSERT INTO `body_measurements` (`timestamp`, `date_jour`, `poids_kg`, `taille_cm`) " +
                    "SELECT CAST(strftime('%s','now') AS INTEGER) * 1000, date('now','localtime'), `poids_kg`, `taille_cm` " +
                    "FROM `user` WHERE `id` = ${UserEntity.SINGLE_USER_ID}"
            )

            // Activités physiques
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `activities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL, `date_jour` TEXT NOT NULL, `nom` TEXT NOT NULL, `sport` TEXT NOT NULL, " +
                    "`duree_min` INTEGER NOT NULL, `intensite` TEXT NOT NULL, `calories` INTEGER NOT NULL, " +
                    "`calories_estimees` INTEGER NOT NULL, `source` TEXT NOT NULL, `description` TEXT)"
            )
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_activities_date_jour` ON `activities` (`date_jour`)")

            // Rappels (désactivés par défaut pour un profil existant)
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `reminders` (`meal_type` TEXT NOT NULL, `enabled` INTEGER NOT NULL, " +
                    "`hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, PRIMARY KEY(`meal_type`))"
            )
            ReminderEntity.defaults(enabled = false).forEach { r ->
                connection.prepare(
                    "INSERT OR REPLACE INTO `reminders` (`meal_type`, `enabled`, `hour`, `minute`) VALUES (?, 0, ?, ?)"
                ).use { statement ->
                    statement.bindText(1, r.mealType.name)
                    statement.bindLong(2, r.hour.toLong())
                    statement.bindLong(3, r.minute.toLong())
                    statement.step()
                }
            }

            // Réglages
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `settings` (`id` INTEGER NOT NULL, `theme_mode` TEXT NOT NULL, " +
                    "`couleurs_dynamiques` INTEGER NOT NULL, `bonus_activite` INTEGER NOT NULL, " +
                    "`part_bonus_pct` INTEGER NOT NULL, `rappels_intelligents` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            connection.execSQL(
                "INSERT OR REPLACE INTO `settings` (`id`, `theme_mode`, `couleurs_dynamiques`, `bonus_activite`, " +
                    "`part_bonus_pct`, `rappels_intelligents`) VALUES (${SettingsEntity.SINGLE_ID}, 'SYSTEME', 1, 1, 100, 1)"
            )
        }
    }

    /**
     * v2 → v3 (Kcalyou V2) : jours actifs des rappels, écran Nouveautés, nettoyage des photos
     * venant de la galerie.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `reminders` ADD COLUMN `days` INTEGER NOT NULL DEFAULT 127")
            connection.execSQL("ALTER TABLE `settings` ADD COLUMN `derniere_version_vue` INTEGER NOT NULL DEFAULT 0")
            connection.execSQL("ALTER TABLE `settings` ADD COLUMN `nettoyage_galerie` INTEGER NOT NULL DEFAULT 1")
            connection.execSQL("ALTER TABLE `meals` ADD COLUMN `photo_expire_jour` TEXT")
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `gallery_cleanup` (`uri` TEXT NOT NULL, `date_jour` TEXT NOT NULL, PRIMARY KEY(`uri`))"
            )
        }
    }

    /** v3 → v4 (Kcalyou 2.2) : heure de rappel propre à chaque jour de la semaine. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(connection: SQLiteConnection) {
            // Vide = ancien format (même heure pour les jours actifs) : rien d'autre à convertir.
            connection.execSQL("ALTER TABLE `reminders` ADD COLUMN `schedule` TEXT NOT NULL DEFAULT ''")
        }
    }

    /** v4 → v5 (Kcalyou 2.3.1) : texte saisi pour l'analyse d'un repas (gardé 7 jours). */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `meals` ADD COLUMN `prompt` TEXT")
        }
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}
