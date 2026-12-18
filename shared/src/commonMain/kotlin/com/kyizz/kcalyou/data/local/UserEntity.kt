package com.kyizz.kcalyou.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Profil unique de l'utilisateur (application 100 % locale, sans compte).
 * La clé primaire est fixe : une seule ligne existe toujours dans la table.
 */
@Entity(tableName = "user")
data class UserEntity(
    @PrimaryKey
    val id: Int = SINGLE_USER_ID,
    val prenom: String,
    val age: Int,
    @ColumnInfo(name = "poids_kg")
    val poidsKg: Double,
    @ColumnInfo(name = "taille_cm")
    val tailleCm: Int,
    val sexe: Sexe,
    @ColumnInfo(name = "niveau_activite")
    val niveauActivite: NiveauActivite,
    val objectif: Objectif,
    @ColumnInfo(name = "calories_cibles")
    val caloriesCibles: Int,
    @ColumnInfo(name = "proteines_cibles")
    val proteinesCibles: Int,
    @ColumnInfo(name = "glucides_cibles")
    val glucidesCibles: Int,
    @ColumnInfo(name = "lipides_cibles")
    val lipidesCibles: Int,
    @ColumnInfo(name = "onboarding_termine")
    val onboardingTermine: Boolean = false,
    @ColumnInfo(name = "tuto_termine")
    val tutoTermine: Boolean = false,
    // ---- Composition corporelle (facultative, v2)
    @ColumnInfo(name = "masse_grasse_pct")
    val masseGrassePct: Double? = null,
    @ColumnInfo(name = "masse_musculaire_kg")
    val masseMusculaireKg: Double? = null,
    @ColumnInfo(name = "eau_pct")
    val eauPct: Double? = null,
    /** true : les cibles ont été saisies à la main et ne sont plus recalculées automatiquement. */
    @ColumnInfo(name = "cibles_personnalisees", defaultValue = "0")
    val ciblesPersonnalisees: Boolean = false
) {
    companion object {
        const val SINGLE_USER_ID = 1
    }
}
