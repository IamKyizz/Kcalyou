# Kcalyou 🪨

**Application Android de suivi des calories et des macros, avec analyse des repas par IA (Gemini) et une mascotte : Pierrot.**

Tu décris ton repas (texte, photo ou voix), l'IA estime les calories et les macros, tu valides, et Kcalyou suit ta journée avec des anneaux de progression.

## Fonctionnalités

- 🍽️ **Ajout de repas par IA** : description texte, photo ou message vocal, analysés par Google Gemini. Tu vérifies et ajustes avant d'ajouter.
- 🎯 **Objectifs personnalisés** : un quiz de départ calcule tes besoins en calories et en macros (protéines, glucides, lipides).
- 🔬 **Dépense mesurée** : avec tes repas notés et 2 à 3 pesées par semaine, l'objectif se cale peu à peu sur ta dépense réelle.
- 💍 **Anneaux de progression** sur le jour et sur la semaine.
- 🏃 **Activité physique** prise en compte dans le bilan du jour.
- ⚖️ **Suivi du poids** et écran de progression.
- 📋 **Dupliquer un repas** d'un autre jour, sans repasser par l'IA.
- 🔔 **Rappels** configurables jour par jour.
- 🪨 **Pierrot**, la mascotte, qui commente ta journée et s'habille selon les saisons et les fêtes.
- 🧭 Visite guidée au premier lancement et écran « Nouveautés » après chaque mise à jour.

## Stack technique

- Kotlin, Jetpack Compose, Material 3 (couleurs dynamiques Material You)
- Architecture MVVM (ViewModel + StateFlow)
- Room pour la base locale (schémas dans `app/schemas`)
- Navigation Compose
- API Google Gemini pour l'analyse nutritionnelle
- minSdk 26 (Android 8.0), targetSdk 36

## Compiler le projet

1. Cloner le dépôt et l'ouvrir dans Android Studio.
2. Créer une clé API Gemini gratuite sur [Google AI Studio](https://aistudio.google.com/apikey).
3. Ajouter cette ligne dans `local.properties` à la racine du projet (ce fichier n'est jamais commité) :

   ```properties
   GEMINI_API_KEY=ta_cle_ici
   ```

   La variable d'environnement `GEMINI_API_KEY` fonctionne aussi.
4. Lancer l'application sur un appareil ou un émulateur.

Sans clé, l'application fonctionne mais l'analyse IA des repas affiche un message d'erreur explicite.

## Confidentialité

Toutes les données (profil, repas, poids) restent stockées localement sur le téléphone. Seules les descriptions, photos ou enregistrements de repas que tu soumets sont envoyés à l'API Gemini pour l'analyse.

## Auteur

Développé par [IamKyizz](https://github.com/IamKyizz).
