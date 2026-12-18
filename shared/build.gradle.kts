import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// ---------------------------------------------------------------------------
// Module partagé Android + iOS : données (Room), IA (Gemini), interface (Compose Multiplatform).
// L'app Android (:app) et l'app iOS (iosApp/) ne contiennent que leur point d'entrée.
// ---------------------------------------------------------------------------
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Clé API Gemini lue dans local.properties (jamais commitée) ou la variable d'environnement.
// Ligne attendue dans local.properties :  GEMINI_API_KEY=AIza...
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val geminiApiKey: String = localProperties.getProperty("GEMINI_API_KEY")
    ?: System.getenv("GEMINI_API_KEY")
    ?: ""
if (geminiApiKey.isBlank()) {
    logger.warn(
        "⚠️ GEMINI_API_KEY absente de local.properties : l'analyse IA des repas " +
            "affichera une erreur explicite tant que la clé n'est pas renseignée."
    )
}

// Remplace l'ancien BuildConfig.GEMINI_API_KEY (BuildConfig n'existe que sur Android).
val generatedConfigDir = layout.buildDirectory.dir("generated/kcalyou/commonMain/kotlin")
val appVersionName: String = providers.gradleProperty("kcalyou.versionName").get()
val generateAppConfig by tasks.registering {
    val key = geminiApiKey
    val version = appVersionName
    val outDir = generatedConfigDir
    inputs.property("geminiKey", key)
    inputs.property("version", version)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/kyizz/kcalyou/AppConfig.kt").asFile
        file.parentFile.mkdirs()
        val escaped = key.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
        file.writeText(
            "package com.kyizz.kcalyou\n\n" +
                "/** Généré à la compilation (voir shared/build.gradle.kts). */\n" +
                "internal object AppConfig {\n" +
                "    const val GEMINI_API_KEY: String = \"$escaped\"\n" +
                "    const val VERSION_NAME: String = \"$version\"\n" +
                "}\n"
        )
    }
}

kotlin {
    androidLibrary {
        namespace = "com.kyizz.kcalyou.shared"
        compileSdk = 36
        minSdk = 26
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateAppConfig)
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.ui)
                implementation(compose.animation)
                implementation(compose.material3)
                implementation(libs.jb.material.icons.extended)
                implementation(libs.jb.lifecycle.viewmodel.compose)
                implementation(libs.jb.lifecycle.runtime.compose)
                implementation(libs.jb.navigation.compose)
                api(libs.androidx.room.runtime)
                implementation(libs.androidx.sqlite.bundled)
                implementation(libs.ktor.client.core)
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.datetime)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.io.core)
                implementation(libs.coil3.compose)
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
