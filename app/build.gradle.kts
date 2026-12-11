import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.psyberition.indexium"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.psyberition.indexium"
        minSdk = 26
        targetSdk = 35
        versionCode = 23
        versionName = "0.9.1"
    }

    // Release signing for the GitHub build. The keystore lives outside the repo; its path comes from
    // local.properties (sideload.keystore=...) or the INDEXIUM_SIDELOAD_KEYSTORE environment variable.
    // Without it the build falls back to debug signing. Only debug-style keystores are expected here.
    signingConfigs {
        create("githubRelease") {
            val local = Properties().apply {
                rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
            }
            fun setting(key: String, env: String): String? =
                local.getProperty(key) ?: System.getenv(env)
            val path = setting("sideload.keystore", "INDEXIUM_SIDELOAD_KEYSTORE")
            if (path != null && file(path).exists()) {
                storeFile = file(path)
                storePassword = setting("sideload.storePassword", "INDEXIUM_SIDELOAD_STORE_PASSWORD") ?: "android"
                keyAlias = setting("sideload.keyAlias", "INDEXIUM_SIDELOAD_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = setting("sideload.keyPassword", "INDEXIUM_SIDELOAD_KEY_PASSWORD") ?: "android"
            } else {
                initWith(signingConfigs.getByName("debug"))
            }
        }
    }

    // The GitHub build checks GitHub Releases and links to the download; the Play build has no update code.
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            signingConfig = signingConfigs.getByName("githubRelease")
        }
        create("play") {
            dimension = "distribution"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.palette)

    testImplementation(libs.junit)
    // Real org.json for the updater's release-parsing tests (the Android stubs throw on the JVM).
    "testGithubImplementation"("org.json:json:20240303")
}
