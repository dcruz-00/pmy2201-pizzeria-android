package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppClientes
import cl.duoc.pizzeriaapp.ui.clientes.ClientesViewModel

// Gestión de clientes: registrar un cliente y ver los clientes registrados.
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra y se
// vuelve a la pantalla principal, que sigue en la pila (ver ActividadBase.volver).
class ClientesActivity : ActividadBase() {

    private val viewModel: ClientesViewModel by viewModels { ClientesViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppClientes(viewModel, onVolver = ::volver) }
    }
}
