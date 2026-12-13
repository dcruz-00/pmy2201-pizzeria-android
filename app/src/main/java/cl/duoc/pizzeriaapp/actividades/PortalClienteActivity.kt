package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.ui.AppPortalCliente
import cl.duoc.pizzeriaapp.ui.portal.PortalClienteViewModel

// Portal del cliente (EFT): lo que ve un cliente al iniciar sesión. Solo para el rol CLIENTE.
class PortalClienteActivity : ActividadBase() {

    override val rolRequerido: Rol? = Rol.CLIENTE

    private val viewModel: PortalClienteViewModel by viewModels { PortalClienteViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppPortalCliente(viewModel, onCerrarSesion = ::cerrarSesion) }
    }
}
