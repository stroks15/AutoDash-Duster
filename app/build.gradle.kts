plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.stroks.autodash"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.stroks.autodash"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        // Permite instalar / probar sin Play durante el desarrollo.
        // En producción, Android Auto exige la categoría y los metadatos
        // del Manifest; ver README.md, sección "Limitaciones reales".
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // Para probar con UnknownAuto / sideload es imprescindible
            // el debug firmado o un release firmado con tu keystore.
            isDebuggable = true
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
        buildConfig = true
    }
}

dependencies {
    // ---- Core / UI teléfono (solo pantalla de ayuda, el tablero va por Car App) ----
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")

    // ---- Corrutinas ----
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // ---- Android Auto / Car App Library (OFICIAL) ----
    // app: la API de templates. app-projected: la implementación para
    // teléfono proyectado (Android Auto). Sin app-projected, el host
    // del auto no puede renderizar la app.
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0")
    // Opcional, solo si luego se compila variante para Automotive OS (AAOS):
    // implementation("androidx.car.app:app-automotive:1.7.0")

    // ---- Ubicación / velocidad real (GPS) ----
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // ---- Multimedia / Spotify ----
    // MediaSessionManager + MediaController para controlar Spotify sin
    // abrir su app. No depende de NotificationListener para lo básico.
    implementation("androidx.media:media:1.7.0")

    // ---- Shizuku (OPCIONAL, no es requisito para Android Auto) ----
    // Solo se usa en ShizukuHelper, con comprobación en runtime.
    // Si no quieres Shizuku, borra estas 2 líneas y la clase ShizukuHelper.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
