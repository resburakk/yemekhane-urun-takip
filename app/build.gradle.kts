import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Firebase ayar dosyası depoya yüklendiyse bulut bağlantısı etkinleşir.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.yemekhane.uruntakip"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.yemekhane.uruntakip"
        minSdk = 35
        targetSdk = 36
        // Her GitHub derlemesinde sürüm numarası artar; yeni APK eskisinin üzerine güncelleme olarak kurulur.
        val derlemeNo = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        versionCode = 1 + derlemeNo
        versionName = "2.0.$derlemeNo"
    }

    // Sabit imza: tüm derlemeler aynı anahtarla imzalanır, böylece silmeden güncellenebilir.
    signingConfigs {
        create("urun") {
            storeFile = rootProject.file("imza/urun.jks")
            storePassword = "urunTakip2026"
            keyAlias = "urun"
            keyPassword = "urunTakip2026"
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("urun") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("urun")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    implementation(platform("com.google.firebase:firebase-bom:33.15.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")
}
