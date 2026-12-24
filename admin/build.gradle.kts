import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// إعداد Firebase يُقرأ من app/google-services.json، فلا يحتاج تطبيق الإدارة ملفاً منفصلاً.
// إن سجّلت com.knight7.admin في Firebase ونزّلت الملف من جديد، يُستخدم معرّفه تلقائياً.
@Suppress("UNCHECKED_CAST")
val firebase: Map<String, String> = run {
    val root = JsonSlurper().parse(rootProject.file("app/google-services.json")) as Map<String, Any>
    val project = root["project_info"] as Map<String, Any>
    val clients = root["client"] as List<Map<String, Any>>
    fun info(c: Map<String, Any>) = c["client_info"] as Map<String, Any>
    val client = clients.firstOrNull {
        (info(it)["android_client_info"] as Map<String, Any>)["package_name"] == "com.knight7.admin"
    } ?: clients.first()
    mapOf(
        "google_app_id" to info(client)["mobilesdk_app_id"] as String,
        "google_api_key" to (client["api_key"] as List<Map<String, Any>>).first()["current_key"] as String,
        "project_id" to project["project_id"] as String,
        "gcm_defaultSenderId" to project["project_number"] as String,
    )
}

android {
    namespace = "com.knight7.admin"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.knight7.admin"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.0"
        firebase.forEach { (k, v) -> resValue("string", k, v) }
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
}
