plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
}
android {
    namespace = "com.ybvr.ybvrmobiledemoapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ybvr.ybvrmobiledemoapp"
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
        // Matches the :sdk module, which targets Java 11 bytecode.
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
    // material3 / animation mutually consistent. 2024.09 pairs with activity-compose 1.9.x,
    // lifecycle 2.8.x, navigation 2.8.x, and the Kotlin 2.0 Compose compiler plugin.
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material")
    implementation("androidx.navigation:navigation-compose:2.8.3")

    // SDK runtime deps (sdk-usage-guide.md §2): the SDK is compiled against these versions.
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-core:2.3.1")
    implementation("io.coil-kt:coil-compose:2.4.0")
    implementation("com.google.code.gson:gson:2.8.8")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // The whole ExoPlayer graph arrives transitively through this one coordinate.
    implementation("com.ybvr:sdk:28.1.261000")

    // Optional. :sdk already brings guava 27.1-android transitively (exoplayer-common
    // declares it as `api`, and the POM carries that through), which is enough for
    // DefaultTrackSelector's static init. This line only upgrades the resolved version
    // to match the sibling demo apps; drop it and playback still works.
    implementation("com.google.guava:guava:31.1-android")

    implementation("androidx.compose.runtime:runtime-livedata")
    // No androidx.multidex: minSdk 26 uses the platform's native multidex, and the support
    // library is only needed below API 21.


    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
