import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firma di release: letta da keystore.properties (non versionato) oppure da variabili d'ambiente.
// Se mancano, la build release viene prodotta non firmata.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    keystoreProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "it.spamblocker"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "it.spamblocker"
        // CallScreeningService + RoleManager.ROLE_CALL_SCREENING richiedono Android 10 (API 29)
        minSdk = 29
        targetSdk = 36
        versionCode = 5
        versionName = "1.4"
    }

    // F-Droid: niente blocco cifrato con l'elenco delle dipendenze (leggibile solo da Google)
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        val storeFilePath = signingValue("storeFile", "SPAMBLOCKER_STORE_FILE")
        if (storeFilePath != null) {
            create("release") {
                storeFile = file(storeFilePath)
                storePassword = signingValue("storePassword", "SPAMBLOCKER_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SPAMBLOCKER_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SPAMBLOCKER_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.libphonenumber)

    testImplementation(libs.junit)
}
