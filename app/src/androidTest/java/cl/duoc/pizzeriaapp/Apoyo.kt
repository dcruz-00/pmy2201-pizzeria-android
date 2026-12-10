package cl.duoc.pizzeriaapp

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.platform.app.InstrumentationRegistry

// Apoyo común de las pruebas instrumentadas (corren en el emulador, dentro del proceso de la app).

// Los datos de demostración tardan LATENCIA_SIMULADA_MS en cargarse: se espera a que aparezca
// un texto antes de interactuar con la pantalla.
fun ComposeTestRule.esperarTexto(texto: String, subcadena: Boolean = false, tiempoMs: Long = 5_000) {
    waitUntil(tiempoMs) { onAllNodesWithText(texto, substring = subcadena).fetchSemanticsNodes().isNotEmpty() }
}

// En Android 13+ PedidosActivity pide el permiso de notificaciones al abrirse; el diálogo del
// sistema taparía la pantalla. Se concede antes de abrirla, como si el usuario ya hubiera aceptado.
fun concederPermisoNotificaciones() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val instrumentacion = InstrumentationRegistry.getInstrumentation()
        instrumentacion.uiAutomation.grantRuntimePermission(
            instrumentacion.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS
        )
    }
}
