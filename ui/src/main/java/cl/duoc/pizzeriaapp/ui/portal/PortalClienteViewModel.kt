package cl.duoc.pizzeriaapp.ui.portal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.repositorio.AutenticacionRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class EstadoPortal(val cliente: UsuarioSesion)

// ViewModel del portal del cliente (EFT). Etapa 2: solo la sesión; la etapa 7 agrega los
// pedidos, el historial y las promociones del cliente.
class PortalClienteViewModel(autenticacion: AutenticacionRepository) : ViewModel() {

    val estado: StateFlow<EstadoPortal?> =
        autenticacion.sesion.filterNotNull().map { EstadoPortal(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { PortalClienteViewModel(datos.autenticacion) }
        }
    }
}
