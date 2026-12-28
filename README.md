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

## Installer l'application

1. Télécharger le fichier `.apk` de la [dernière version](https://github.com/IamKyizz/Kcalyou/releases/latest) sur le téléphone (Android 8.0 minimum).
2. L'ouvrir et autoriser l'installation depuis cette source si Android le demande.
3. Répondre au quiz, puis suivre le tutoriel intégré pour ajouter sa propre clé API Gemini, à créer sur [Google AI Studio](https://aistudio.google.com/apikey) (18 ans minimum, d'après les conditions de Google).

La clé est gardée sur le téléphone et survit aux mises à jour. Elle se remplace dans Réglages > Clé API Gemini.

## Compiler le projet

Cloner le dépôt, l'ouvrir dans Android Studio et lancer l'application : la clé se saisit dans l'app.

Pour ne pas la retaper pendant le développement, ajouter cette ligne dans `local.properties` (jamais commité). Elle ne sert qu'aux builds debug, un APK release n'en contient jamais :

```properties
GEMINI_API_KEY=ta_cle_ici
```

### Publier une version

Augmenter `versionCode` et `appVersion` dans `app/build.gradle.kts`, puis publier une release GitHub avec le tag `v<version>` : le workflow [APK](.github/workflows/release.yml) compile l'APK, le signe et l'attache à la release. Il a besoin du secret `KEYSTORE_BASE64` (le keystore encodé en base64). Lancé à la main depuis l'onglet Actions, il produit le même APK sans rien publier.

Pour le générer sur sa machine :

```bash
./gradlew assembleRelease
```

L'APK signé se trouve dans `app/build/outputs/apk/release/`. Il est signé avec le keystore de debug de la machine, ou avec un keystore dédié si `local.properties` contient `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` et `RELEASE_KEY_PASSWORD`. Il faut garder le même keystore d'une version à l'autre : Android refuse sinon la mise à jour.

## Confidentialité

Toutes les données (profil, repas, poids) restent stockées localement sur le téléphone. Seules les descriptions, photos ou enregistrements de repas que tu soumets sont envoyés à l'API Gemini pour l'analyse. La clé API reste sur l'appareil et n'est envoyée qu'à Google.

## Auteur

Développé par [IamKyizz](https://github.com/IamKyizz).
