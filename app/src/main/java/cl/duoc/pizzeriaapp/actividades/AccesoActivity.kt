package cl.duoc.pizzeriaapp.actividades

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.ui.AppAcceso
import cl.duoc.pizzeriaapp.ui.acceso.AccesoViewModel
import cl.duoc.pizzeriaapp.ui.acceso.PasoAcceso
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// Punto de entrada de la app (EFT, LAUNCHER en el manifest): inicio de sesión y recuperación
// de contraseña. Si ya hay una sesión vigente, abre directo la pantalla de su rol.
class AccesoActivity : ActividadBase() {

    override val rolRequerido: Rol? = null // pantalla pública

    private val viewModel: AccesoViewModel by viewModels { AccesoViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppAcceso(viewModel) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.ingreso.collect(::entrar) }
                // El código de recuperación llega en una notificación: el permiso se pide al
                // entrar a "Recuperar o activar cuenta", que es cuando se necesita.
                launch {
                    viewModel.estado.filterNotNull().map { it.paso }.distinctUntilChanged().collect { paso ->
                        if (paso == PasoAcceso.SOLICITAR_CODIGO) {
                            pedirPermisoNotificaciones("Sin permiso de notificaciones no verás el código de recuperación.")
                        }
                    }
                }
            }
        }
    }

    // Intent explícito a la pantalla del rol. CLEAR_TASK: el acceso no queda debajo, así
    // "atrás" desde la principal sale de la app en vez de volver al login.
    private fun entrar(usuario: UsuarioSesion) {
        val destino = when (usuario.rol) {
            Rol.PERSONAL -> MainActivity::class.java
            Rol.CLIENTE -> PortalClienteActivity::class.java
        }
        startActivity(Intent(this, destino).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
