plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("io.github.takahirom.roborazzi")
}
android {
    namespace = "ir.ketab.ai"
    compileSdk = 35
    defaultConfig {
        applicationId = "ir.ketab.ai"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
        buildConfigField("String", "API_BASE", "\"http://185.206.168.30:8000\"")
    }
    signingConfigs {
        create("ketab") {
            storeFile = file("ketab-release.p12"); storeType = "pkcs12"
            storePassword = "ketab-yar-2026"; keyAlias = "ketab"; keyPassword = "ketab-yar-2026"
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("ketab")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isReturnDefaultValues = true
        // تست‌های تصویری Robolectric منابع و فونت واقعی را رندر می‌کنند
        unitTests.isIncludeAndroidResources = true
    }
}
dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    // اسکرین‌شات طراحی (فقط debug): ./gradlew recordRoborazziDebug -> app/build/outputs/roborazzi
    testDebugImplementation("org.robolectric:robolectric:4.13")
    testDebugImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testDebugImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    testDebugImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
