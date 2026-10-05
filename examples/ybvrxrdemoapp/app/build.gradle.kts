plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
}
android {
    namespace = "com.ybvr.ybvrxrdemoapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ybvr.ybvrxrdemoapp"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        multiDexEnabled = true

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
        // Jetpack XR libraries are compiled for JVM 11; match them.
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    // The Compose compiler is provided by the org.jetbrains.kotlin.plugin.compose plugin
    // (Kotlin 2.0+), so composeOptions.kotlinCompilerExtensionVersion is not needed.
    packagingOptions {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {

    implementation("androidx.core:core-ktx:1.10.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Single source of truth for all Compose artifact versions. Everything below that is a
    // Compose library is left unversioned so it resolves from this BOM — keeping ui / material /
    // material3 / animation mutually consistent (the mismatch that previously crashed
    // CircularProgressIndicator). 2024.09 pairs with activity-compose 1.9.x, lifecycle 2.8.x,
    // navigation 2.8.x, and the Kotlin 2.0 Compose compiler plugin.
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.3")

    // Jetpack XR (Compose for XR + SceneCore + ARCore head pose). Versions per
    // sdk-usage-android-xr.md §2 — Compose XR is still alpha; pin and re-check on upgrade.
    implementation("androidx.xr.compose:compose:1.0.0-alpha16")
    implementation("androidx.xr.scenecore:scenecore:1.0.0-beta01")
    implementation("androidx.xr.arcore:arcore:1.0.0-beta01")
    implementation("androidx.xr.runtime:runtime:1.0.0-beta01")
    // SDK runtime deps (sdk-usage-guide.md §2): the SDK is compiled against these versions.
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-core:2.3.1")
    implementation("io.coil-kt:coil-compose:2.4.0")
    implementation("com.google.code.gson:gson:2.8.8")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.ar:core:1.23.0")
    implementation("com.google.guava:guava:31.1-android")
    implementation("com.google.ar.sceneform:sceneform-base:1.17.1")
    // The whole ExoPlayer graph arrives transitively through this one coordinate.
    implementation("com.ybvr:sdk:28.1.261000")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("androidx.multidex:multidex:2.0.1")


    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
