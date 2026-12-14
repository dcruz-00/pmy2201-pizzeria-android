package cl.duoc.pizzeriaapp

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.pizzeriaapp.datos.CUENTA_PERSONAL
import cl.duoc.pizzeriaapp.datos.CuentaDemostracion
import cl.duoc.pizzeriaapp.repositorio.ResultadoLogin
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

// Apoyo común de las pruebas instrumentadas (corren en el emulador, dentro del proceso de la app).

// Los datos se leen de Room en segundo plano: se espera a que aparezca un texto antes de
// interactuar con la pantalla.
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

// EFT: las pantallas del personal exigen sesión. Esta regla la inicia ANTES de que la regla de
// Compose abra la Activity (por eso va con order = 0). cuenta = null: deja la sesión cerrada
// (para probar el acceso). Las pruebas usan la base de datos real de la app: si se cambió la
// contraseña de la cuenta de demostración a mano, desinstalar la app antes de correrlas.
class ReglaSesion(private val cuenta: CuentaDemostracion? = CUENTA_PERSONAL) : ExternalResource() {
    override fun before() {
        concederPermisoNotificaciones() // si no, el diálogo del permiso tapa la pantalla
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PizzeriaApplication
        runBlocking {
            app.datos.autenticacion.cerrarSesion()
            if (cuenta != null) {
                val resultado = app.datos.autenticacion.iniciarSesion(cuenta.correo, cuenta.contrasena)
                check(resultado is ResultadoLogin.Exitoso) { "No se pudo iniciar sesión con ${cuenta.correo}: $resultado" }
            }
        }
    }
}
