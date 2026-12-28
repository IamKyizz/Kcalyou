import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
}

// ---------------------------------------------------------------------------
// local.properties (jamais commité), tout est facultatif :
//  - GEMINI_API_KEY=...  préremplit la clé des builds DEBUG. Les builds release n'en contiennent
//    jamais : une clé dans un APK public se récupère en quelques secondes.
//  - RELEASE_STORE_FILE / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS / RELEASE_KEY_PASSWORD :
//    keystore de signature de l'APK. Sans eux, celui de debug de cette machine est utilisé.
// ---------------------------------------------------------------------------
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val geminiApiKey: String = localProperties.getProperty("GEMINI_API_KEY")
    ?: System.getenv("GEMINI_API_KEY")
    ?: ""

val appVersion = "2.5.1"
val releaseStoreFile: String? = localProperties.getProperty("RELEASE_STORE_FILE")

// APK nommé Kcalyou-<version>-release.apk
base.archivesName = "Kcalyou-$appVersion"

android {
    namespace = "com.kyizz.kcalyou"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kyizz.kcalyou"
        minSdk = 26
        targetSdk = 36
        // À chaque mise à jour : incrémenter ces deux valeurs + ajouter la note dans WhatsNewScreen.kt
        // (une seule petite fonctionnalité → X.Y.Z, sans note de version)
        versionCode = 9
        versionName = appVersion

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "GEMINI_API_KEY", "\"\"")
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
        }
        release {
            // Android refuse une mise à jour signée autrement que la version installée :
            // garder le même keystore d'une version à l'autre, et en faire une copie.
            signingConfig = signingConfigs.getByName(if (releaseStoreFile != null) "release" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // ./gradlew testDebugUnitTest -Pkcalyou.previews=true → génère les aperçus PNG (app/build/previews)
        unitTests.all { test ->
            test.systemProperty("kcalyou.previews", project.findProperty("kcalyou.previews")?.toString() ?: "false")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

kapt {
    correctErrorTypes = true
    arguments {
        arg("room.schemaLocation", "$projectDir/schemas")
        arg("room.incremental", "true")
        arg("room.generateKotlin", "false")
    }
}

dependencies {
    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Lifecycle / ViewModel / StateFlow -> Compose
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Compose + Material 3 (Material You / couleurs dynamiques)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)

    // Room (kapt, pas de KSP)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    // Réseau : API REST officielle Gemini (generativelanguage.googleapis.com)
    implementation(libs.okhttp)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Affichage des photos de repas
    implementation(libs.coil.compose)

    // Tests
    testImplementation(libs.junit)
    // org.json réel pour les tests JVM (android.jar ne fournit que des stubs)
    testImplementation(libs.org.json)
    // Rendu des composables sur la JVM (aperçus de la mascotte et des anneaux)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
