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

val licenseSaltRaw = secretProp("license.salt", "LICENSE_SALT")?.trim('"')?.trim('\'')
val isReleaseBuild = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
if (isReleaseBuild && licenseSaltRaw == null) {
    throw GradleException(
        "Build rilis memerlukan license.salt (local.properties) atau LICENSE_SALT (environment). " +
            "Fallback salt debug tidak diizinkan untuk produksi."
    )
}
val licenseSalt = (licenseSaltRaw ?: "rafadsp-debug-local-activation")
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
        versionCode = 10
        versionName = "2.2.6"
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
            // R8 aktif hanya untuk rilis yang benar-benar ditandatangani;
            // build rilis lokal tanpa keystore tetap bisa diuji tanpa obfuskasi.
            isMinifyEnabled = hasReleaseSigning
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    defaultConfig {
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17 -O3"
            }
        }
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

tasks.register("bumpVersionPatch") {
    doLast {
        val file = file("build.gradle.kts")
        var text = file.readText()
        
        // Regex untuk menemukan versionName (X.Y.Z)
        val versionNameRegex = """versionName\s*=\s*"(\d+)\.(\d+)\.(\d+)"""".toRegex()
        val match = versionNameRegex.find(text)
        
        if (match != null) {
            val major = match.groupValues[1]
            val minor = match.groupValues[2]
            val patch = match.groupValues[3].toInt() + 1
            val newVersionName = "$major.$minor.$patch"
            text = text.replace(match.value, """versionName = "$newVersionName"""")
            
            // Regex untuk menemukan versionCode
            val versionCodeRegex = """versionCode\s*=\s*(\d+)""".toRegex()
            val matchCode = versionCodeRegex.find(text)
            if (matchCode != null) {
                val newVersionCode = matchCode.groupValues[1].toInt() + 1
                text = text.replace(matchCode.value, """versionCode = $newVersionCode""")
            }
            
            file.writeText(text)
            println("Versi berhasil dinaikkan ke: $newVersionName (Code: ${matchCode?.groupValues?.get(1)?.toInt()?.plus(1)})")
        } else {
            println("Gagal menemukan format versionName di build.gradle.kts")
        }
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
    testImplementation("org.json:json:20240303")
}
