plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
    // Meta Spatial SDK build plugin. Resolved from mavenCentral via settings.gradle's
    // pluginManagement; its version must match the meta-spatial-sdk-* libraries below.
    id("com.meta.spatial.plugin") version "0.13.2"
}
android {
    namespace = "com.ybvr.ybvrquestdemoapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ybvr.ybvrquestdemoapp"
        // Horizon OS is Android 14 (API 34), and the Spatial SDK requires it.
        minSdk = 34
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        // The Spatial SDK is built for Java 17; the :sdk module's Java 11 bytecode consumes fine.
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packagingOptions {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Duplicated across the Spatial SDK artifacts.
            excludes += setOf("META-INF/LICENSE", "LICENSE", "LICENSE.CC0", "LICENSE.blob",
                "LICENSE.Apachev2", "LICENSE.MIT")
        }
    }
}

dependencies {

    implementation("androidx.core:core-ktx:1.10.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Same Compose BOM as ybvrmobiledemoapp, so the shared composables resolve identically.
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material")
    implementation("androidx.navigation:navigation-compose:2.8.3")

    // SDK runtime deps (sdk-usage-guide.md §2) — same set as ybvrmobiledemoapp.
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-core:2.3.1")
    implementation("io.coil-kt:coil-compose:2.4.0")
    implementation("com.google.code.gson:gson:2.8.8")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // The whole ExoPlayer graph arrives transitively through this one coordinate.
    implementation("com.ybvr:sdk:28.1.261000")
    implementation("com.google.guava:guava:31.1-android")
    implementation("androidx.compose.runtime:runtime-livedata")

    // Meta Spatial SDK — the immersive side (ImmersiveActivity). The 2D side needs none of it.
    val spatialSdk = "0.13.2"
    implementation("com.meta.spatial:meta-spatial-sdk:$spatialSdk")
    implementation("com.meta.spatial:meta-spatial-sdk-vr:$spatialSdk")
    implementation("com.meta.spatial:meta-spatial-sdk-toolkit:$spatialSdk")
    implementation("com.meta.spatial:meta-spatial-sdk-compose:$spatialSdk")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
