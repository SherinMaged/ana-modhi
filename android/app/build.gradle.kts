plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sherinmaged.anamodhi"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.sherinmaged.anamodhi"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // محرك التعرف على الكلام العربي دون إنترنت (نفس عائلة محرك نسخة ويندوز).
    implementation("com.alphacephei:vosk-android:0.3.47")
    // اتصال WebSocket لخدمة الصوت العصبي (سلمى) في EdgeSalma.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
