import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Konfigurasi lokal (license.salt & keystore signing) dibaca dari local.properties
// (tidak di-commit) atau environment variable CI.
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun secretProp(propKey: String, envKey: String): String? =
    localProps.getProperty(propKey)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(envKey)?.trim()?.takeIf { it.isNotEmpty() }

val licenseSalt = (secretProp("license.salt", "LICENSE_SALT")?.trim('"')?.trim('\'')
    ?: "rafadsp-debug-local-activation")
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val releaseStoreFile = secretProp("release.storeFile", "KEYSTORE_PATH")?.let { file(it) }
val releaseStorePassword = secretProp("release.storePassword", "KEYSTORE_PASSWORD")
val releaseKeyAlias = secretProp("release.keyAlias", "KEY_ALIAS")
val releaseKeyPassword = secretProp("release.keyPassword", "KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.exists() &&
    !releaseStorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty()

android {
    namespace = "com.rafa.audiodsp"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.rafa.audiodsp"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "2.0.0"
        buildConfigField("String", "LICENSE_SALT", "\"$licenseSalt\"")
        buildConfigField("int", "TRIAL_DAYS", "7")
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2024.05.00")
    implementation(composeBom)
    
    // UI Libraries
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    
    // Lifecycle & Navigation (selaras dengan Compose BOM 2024.05.00 / Compose UI 1.6.x)
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    
    // Debugging UI
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Unit test logika murni (JVM lokal)
    testImplementation("junit:junit:4.13.2")
}
