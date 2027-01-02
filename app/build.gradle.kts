import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Load optional local signing config from keystore.properties (gitignored) or env vars.
// Never hardcode signing credentials in this file.
val keystoreProperties = Properties().apply {
    val propFile = rootProject.file("keystore.properties")
    if (propFile.isFile) {
        propFile.inputStream().use { load(it) }
    }
}

fun signingValue(propKey: String, envKey: String): String? =
    keystoreProperties.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

val releaseStoreFilePath = signingValue("storeFile", "QSTILE_STORE_FILE")
val releaseStorePassword = signingValue("storePassword", "QSTILE_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "QSTILE_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "QSTILE_KEY_PASSWORD")

android {
    namespace = "com.qstile.coloros"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.qstile.coloros"
        minSdk = 26
        targetSdk = 36
        versionCode = 46
        versionName = "2.2.0"

        vectorDrawables {
            useSupportLibrary = false
        }
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    val isCloneSafe = project.findProperty("cloneSafe")?.toString()?.toBoolean() == true

    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "HAS_SHADE_SYNC", "true")
        }
        create("safe") {
            dimension = "edition"
            buildConfigField("boolean", "HAS_SHADE_SYNC", "false")
            if (isCloneSafe) {
                applicationIdSuffix = ".safe"
                manifestPlaceholders["appLabel"] = "Crossaint Safe"
            }
        }
    }

    val hasReleaseSigning = releaseStoreFilePath != null &&
        releaseStorePassword != null &&
        releaseKeyAlias != null &&
        releaseKeyPassword != null

    signingConfigs {
        if (releaseStoreFilePath != null &&
            releaseStorePassword != null &&
            releaseKeyAlias != null &&
            releaseKeyPassword != null
        ) {
            create("release") {
                storeFile = file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Keep debuggable false for maximum R8 optimization
            isDebuggable = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(false)
            freeCompilerArgs.addAll(
                "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.version",
                "META-INF/INDEX.LIST",
                "kotlin/**",
                "DebugProbesKt.bin"
            )
        }
    }
}

composeCompiler {
    includeSourceInformation.set(false)
    includeTraceMarkers.set(false)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
