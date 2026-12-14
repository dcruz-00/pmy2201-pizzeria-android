// Módulo de UI: pantallas Jetpack Compose, tema y ViewModel.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "cl.duoc.pizzeriaapp.ui"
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
    buildFeatures {
        compose = true
    }
}

dependencies {
    // api: las pantallas y el ViewModel reciben y exponen tipos de :datos (Pizzeria, Cliente,
    // Pedido...), así que quien use :ui (el módulo :app) también necesita verlos.
    api(project(":datos"))
    // implementation: :ui usa las utilidades por dentro, pero no las expone.
    implementation(project(":utilidades"))

    // Jetpack Compose (las versiones las fija el BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Íconos de Material (Home, Person, ShoppingCart, MoreVert...) para la barra y el menú.
    // Material3 ya no los incluye; la versión la fija el BOM.
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // ViewModel: api porque los ViewModels (MainViewModel, RegistroViewModel,
    // ConsultaViewModel) y sus fábricas se usan desde MainActivity, en :app.
    api(libs.androidx.lifecycle.viewmodel.ktx)
    // collectAsStateWithLifecycle(): AppPizzeria observa los StateFlow de los ViewModels.
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Corrutinas: viewModelScope y Dispatchers.Main en Android.
    implementation(libs.kotlinx.coroutines.android)

    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation(libs.junit)
    // Pruebas de integración con Room en la JVM (ver ContenedorDePrueba.kt).
    testImplementation(libs.androidx.sqlite.bundled.jvm)
    // runTest y Dispatchers.setMain para probar los ViewModels en la JVM.
    testImplementation(libs.kotlinx.coroutines.test)
}