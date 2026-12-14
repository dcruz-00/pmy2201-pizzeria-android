// Módulo de datos: modelo y lógica de negocio. No conoce la interfaz.
plugins {
    alias(libs.plugins.android.library)
    // KSP genera en tiempo de compilación el código de Room (DAOs y base de datos).
    alias(libs.plugins.ksp)
}

android {
    namespace = "cl.duoc.pizzeriaapp.datos"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // EFT: 26 (Android 8.0). El hash de contraseñas (PBKDF2WithHmacSHA256) existe en
        // Android solo desde la API 26: en Android 7 el inicio de sesión fallaría.
        minSdk = 26
    }

    testOptions {
        // En la JVM las clases de Android son "cascarones" que lanzan excepción. Con esto
        // devuelven valores por defecto (por ejemplo, el Context vacío de las pruebas de Room).
        unitTests.isReturnDefaultValues = true
        // SQLite para la JVM carga una biblioteca nativa; esto evita el aviso de Java 25.
        unitTests.all { it.jvmArgs("--enable-native-access=ALL-UNNAMED") }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Validaciones y formato (formatearCLP, formatearFecha, regex).
    implementation(project(":utilidades"))
    // Reflection de Kotlin: lectura de @Promocionable y análisis de clases.
    implementation(libs.kotlin.reflect)
    // Corrutinas y Flow: api porque los repositorios exponen Flow y funciones suspend,
    // y :ui (los ViewModels) necesita ver esos tipos.
    api(libs.kotlinx.coroutines.core)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Room (EFT): base de datos SQLite local. room-ktx agrega funciones suspend, Flow y
    // withTransaction; el compilador genera las implementaciones de los DAOs.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    // SQLite compilado para la JVM: las pruebas usan Room con este driver, sin emulador.
    testImplementation(libs.androidx.sqlite.bundled.jvm)
}