package com.kyizz.kcalyou.data.local

/**
 * Énumérations métier. Room les stocke nativement sous forme de String (nom de la constante),
 * aucun TypeConverter n'est nécessaire.
 */

enum class Sexe(val label: String, val emoji: String) {
    HOMME("Homme", "👨"),
    FEMME("Femme", "👩")
}

enum class NiveauActivite(
    val label: String,
    val description: String,
    val emoji: String,
    /** Multiplicateur appliqué au métabolisme de base (facteurs de Harris-Benedict révisés). */
    val multiplicateur: Double
) {
    SEDENTAIRE("Sédentaire", "Peu ou pas d'exercice, travail de bureau", "🛋️", 1.2),
    LEGER("Légèrement actif", "Sport léger 1 à 3 fois par semaine", "🚶", 1.375),
    MODERE("Modérément actif", "Sport modéré 3 à 5 fois par semaine", "🏃", 1.55),
    ACTIF("Actif", "Sport intense 6 à 7 fois par semaine", "🏋️", 1.725),
    TRES_ACTIF("Très actif", "Travail physique + entraînement quotidien", "🔥", 1.9)
}

enum class Objectif(
    val label: String,
    val description: String,
    val emoji: String,
    /** Ajustement calorique quotidien appliqué au TDEE. */
    val ajustementKcal: Int
) {
    PERTE("Perdre du poids", "Déficit modéré de 400 kcal/jour", "📉", -400),
    MAINTIEN("Maintenir mon poids", "Manger à hauteur de mes besoins", "⚖️", 0),
    PRISE("Prendre du poids", "Surplus contrôlé de 300 kcal/jour", "💪", 300)
}

enum class ThemeMode(val label: String) {
    SYSTEME("Système"),
    CLAIR("Clair"),
    SOMBRE("Sombre")
}

enum class Intensite(val label: String, val description: String) {
    LEGERE("Légère", "Tu peux parler sans effort"),
    MODEREE("Modérée", "Respiration accélérée, conversation possible"),
    INTENSE("Intense", "Essoufflé, difficile de parler")
}

/**
 * Sports proposés. Les METs (équivalents métaboliques, Compendium of Physical Activities)
 * servent d'estimation hors-ligne : kcal ≈ MET × poids (kg) × durée (h).
 */
enum class SportType(
    val label: String,
    val emoji: String,
    val metLegere: Double,
    val metModeree: Double,
    val metIntense: Double
) {
    MARCHE("Marche", "🚶", 2.8, 3.5, 5.0),
    COURSE("Course à pied", "🏃", 7.0, 9.8, 12.0),
    VELO("Vélo", "🚴", 4.0, 6.8, 10.0),
    NATATION("Natation", "🏊", 5.0, 7.0, 10.0),
    MUSCULATION("Musculation", "🏋️", 3.5, 5.0, 6.0),
    HIIT("HIIT / Cross-training", "🔥", 6.0, 8.0, 10.0),
    RANDONNEE("Randonnée", "🥾", 4.5, 6.0, 7.5),
    YOGA("Yoga / Pilates", "🧘", 2.0, 3.0, 4.0),
    FOOTBALL("Football", "⚽", 5.0, 7.0, 10.0),
    BASKET("Basket", "🏀", 4.5, 6.5, 8.0),
    TENNIS("Tennis / Padel", "🎾", 5.0, 7.0, 8.0),
    DANSE("Danse", "💃", 3.0, 5.0, 7.0),
    ESCALADE("Escalade", "🧗", 5.0, 7.5, 9.0),
    BOXE("Boxe / Arts martiaux", "🥊", 5.5, 7.8, 12.0),
    RAMEUR("Rameur", "🚣", 4.0, 7.0, 9.5),
    ELLIPTIQUE("Elliptique", "🌀", 4.5, 5.5, 7.0),
    CORDE("Corde à sauter", "🪢", 8.8, 11.0, 12.3),
    AUTRE("Autre activité", "✍️", 3.0, 5.0, 7.0);

    fun met(intensite: Intensite): Double = when (intensite) {
        Intensite.LEGERE -> metLegere
        Intensite.MODEREE -> metModeree
        Intensite.INTENSE -> metIntense
    }
}

enum class MealType(
    val label: String,
    val emoji: String,
    /** Plage horaire [debut, fin[ utilisée pour proposer le bon moment par défaut. */
    val heureDebut: Int,
    val heureFin: Int
) {
    PETIT_DEJ("Petit-déjeuner", "🥐", 4, 11),
    DEJEUNER("Déjeuner", "🍽️", 11, 15),
    GOUTER("Goûter", "🍎", 15, 18),
    DINER("Dîner", "🌙", 18, 28);

    companion object {
        /** Moment de repas correspondant à une heure (0-23). La nuit (0h-4h) compte comme dîner. */
        fun fromHour(hour: Int): MealType {
            val h = if (hour < 4) hour + 24 else hour
            return entries.first { h >= it.heureDebut && h < it.heureFin }
        }
    }
}
