plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.knight7.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.knight7.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "2.5"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core"))
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // أيقونات المنصات (Simple Icons)
    implementation("br.com.devsrsouza.compose.icons:simple-icons:1.1.1")
}
