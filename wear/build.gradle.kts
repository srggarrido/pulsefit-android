plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.pulsefit.wear"
    compileSdk = 35

    defaultConfig {
        // Must match mobile applicationId so Wearable Data Layer messages sync seamlessly
        applicationId = "com.pulsefit"
        minSdk = 30
        targetSdk = 34
        versionCode = 5
        versionName = "1.2.0"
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
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose for Wear OS (Circular UI for Smartwatches)
    implementation(libs.androidx.wear.compose.material)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.navigation)

    // Health Services for Heart Rate Sensor on Smartwatches
    implementation(libs.androidx.health.services.client)
    implementation(libs.guava)
    implementation(libs.androidx.concurrent.futures.ktx)
    implementation(libs.kotlinx.serialization.json)
}
