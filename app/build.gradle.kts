plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "cl.duoc.pizzeriaapp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.duoc.pizzeriaapp"
        // EFT: 26 (Android 8.0). El hash de contraseñas (PBKDF2WithHmacSHA256) existe en
        // Android solo desde la API 26: en Android 7 el inicio de sesión fallaría.
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
            // Corrige un cierre al iniciar causado por R8: ver proguard-rules.pro.
            proguardFiles("proguard-rules.pro")
        }
    }
    testOptions {
        // En la JVM las clases de Android son "cascarones" que lanzan excepción. Con esto
        // devuelven valores por defecto (por ejemplo, el Context vacío de las pruebas de Room).
        unitTests.isReturnDefaultValues = true
        // SQLite para la JVM carga una biblioteca nativa; esto evita el aviso de Java 25.
        unitTests.all { it.jvmArgs("--enable-native-access=ALL-UNNAMED") }
    }

    compileOptions {
        // java.time (LocalDate) viene en Android desde la API 26 (el minSdk desde la EFT). El
        // desugaring se mantiene porque agrega las funciones de Java más nuevas que Android 8
        // todavía no trae.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // Módulo de UI. Por "api", también deja disponibles :datos (ContenedorDatos) y ViewModel.
    implementation(project(":ui"))

    // Implementación de java.time para dispositivos con API menor a 26.
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)               // by viewModels() en MainActivity
    // EFT: WorkManager para las notificaciones automáticas (funcionan con la app cerrada).
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    // Pruebas de integración con Room en la JVM (ver ContenedorDePrueba.kt).
    testImplementation(libs.androidx.sqlite.bundled.jvm)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    // Espresso Intents: verifica (y simula) los intents explícitos e implícitos en las pruebas.
    androidTestImplementation(libs.androidx.espresso.intents)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}