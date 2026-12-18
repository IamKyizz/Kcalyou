package com.kyizz.kcalyou.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Un repas analysé (photo, texte ou vocal) et rattaché à un jour et un moment.
 */
@Entity(
    tableName = "meals",
    indices = [Index(value = ["date_jour"]), Index(value = ["date_jour", "moment_repas"])]
)
data class MealEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Instant d'ajout en millisecondes (epoch). */
    val timestamp: Long,
    /** Jour de rattachement au format yyyy-MM-dd. */
    @ColumnInfo(name = "date_jour")
    val dateJour: String,
    @ColumnInfo(name = "moment_repas")
    val momentRepas: MealType,
    val nom: String,
    val calories: Int,
    val proteines: Int,
    val lipides: Int,
    val glucides: Int,
    /** URI (FileProvider) de la photo stockée localement, null pour un ajout texte/vocal. */
    @ColumnInfo(name = "photo_uri")
    val photoUri: String? = null,
    /** Photo venant de la galerie : sa copie locale est effacée à partir de ce jour (yyyy-MM-dd). */
    @ColumnInfo(name = "photo_expire_jour")
    val photoExpireJour: String? = null,
    /** Texte saisi pour l'analyse (description ou précision écrite d'une photo), effacé après 7 jours. */
    val prompt: String? = null
)

/** Un jour proposé pour la duplication : nombre de repas et calories totales. */
data class MealDayCount(
    @ColumnInfo(name = "date_jour")
    val dateJour: String,
    val nb: Int,
    val calories: Int
)

/**
 * Totaux agrégés d'une journée, utilisés pour les mini-anneaux de la semaine.
 */
data class DailyTotals(
    @ColumnInfo(name = "date_jour")
    val dateJour: String,
    val calories: Int,
    val proteines: Int,
    val lipides: Int,
    val glucides: Int
)
