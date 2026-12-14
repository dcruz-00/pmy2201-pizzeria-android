package cl.duoc.pizzeriaapp.actividades

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.lifecycle.lifecycleScope
import cl.duoc.pizzeriaapp.PizzeriaApplication
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import cl.duoc.pizzeriaapp.servicios.PlanificadorAlertas
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Base común de las Activities (semana 8). Cada Activity solo crea su ViewModel y muestra su
// pantalla; esto evita repetir en todas el acceso a los datos y el tema.
// Todas usan el mismo ContenedorDatos (vive en PizzeriaApplication), así un pedido registrado
// en PedidosActivity aparece en el resumen de MainActivity al volver.
// EFT: también controla el acceso. Cada Activity declara el rol que exige; al mostrarse
// (onStart) se verifica la sesión, y si no hay una vigente con ese rol se vuelve al acceso.
abstract class ActividadBase : ComponentActivity() {

    protected val datos: ContenedorDatos get() = (application as PizzeriaApplication).datos

    // Rol que exige la pantalla. null = pública (solo AccesoActivity).
    protected open val rolRequerido: Rol? = Rol.PERSONAL

    // Mensaje si el usuario niega el permiso de notificaciones (lo define quien lo pide).
    private var mensajeSinPermiso = ""
    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) {
                // EFT: las alertas que esperaban el permiso se revisan y muestran de inmediato.
                PlanificadorAlertas.revisarAhora(this)
            } else {
                Toast.makeText(this, mensajeSinPermiso, Toast.LENGTH_LONG).show()
            }
        }

    // onStart y no onCreate: también se revisa al volver a la app (la sesión pudo vencer o
    // cerrarse en otra pantalla mientras tanto).
    override fun onStart() {
        super.onStart()
        val rol = rolRequerido ?: return
        lifecycleScope.launch {
            val sesion = try {
                datos.autenticacion.sesionActual()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null // si no se puede leer la sesión, se trata como cerrada (lo seguro)
            }
            if (sesion?.rol != rol) irAlAcceso()
        }
    }

    // Abre el acceso como única pantalla: con "atrás" no se vuelve a una pantalla protegida.
    protected fun irAlAcceso() {
        startActivity(
            Intent(this, AccesoActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }

    protected fun cerrarSesion() {
        lifecycleScope.launch {
            datos.autenticacion.cerrarSesion()
            irAlAcceso()
        }
    }

    // Permiso de notificaciones (Android 13+). Cada pantalla lo pide donde se necesita, no al
    // abrir la app, para que el usuario entienda para qué es.
    protected fun pedirPermisoNotificaciones(mensajeSiSeNiega: String) {
        if (Notificaciones.permitidas(this) || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        mensajeSinPermiso = mensajeSiSeNiega
        pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Flecha "volver" de la barra. Si la pantalla se abrió desde fuera de la app (un enlace o una
    // notificación sin la principal debajo), primero abre la principal para no salir de la app.
    protected fun volver() {
        if (isTaskRoot && this !is MainActivity) startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // Se llama desde onCreate, después de super.onCreate.
    protected fun mostrar(contenido: @Composable () -> Unit) {
        enableEdgeToEdge()
        setContent { PizzeriaAppTheme(content = contenido) }
    }
}
