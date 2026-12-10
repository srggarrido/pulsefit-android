plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.pulsefit.mobile"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pulsefit"
        minSdk = 28
        targetSdk = 34
        versionCode = 13
        versionName = "1.2.0"

        // Inject Gemini API Key from local.properties or environment variable
        val geminiApiKey = project.findProperty("GEMINI_API_KEY") as? String ?: ""
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiApiKey\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // WorkManager (Periodic BodyMetrics Reminders & Google Drive DB Backup)
    implementation(libs.androidx.work.runtime.ktx)

    // Android Health Connect (sincronización automática con Samsung Health)
    implementation(libs.androidx.health.connect.client)

    // Lottie Compose for Exercise Technique Animations
    implementation(libs.lottie.compose)

    // Coil ImageLoader for 3D Anatomical GIF Animations (100% Offline from assets)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // Google AI Client SDK for Gemini (AiCoachService)
    implementation(libs.google.generativeai)
    implementation(libs.kotlinx.serialization.json)
}
