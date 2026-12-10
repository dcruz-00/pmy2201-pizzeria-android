package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppClientes
import cl.duoc.pizzeriaapp.ui.registro.RegistroViewModel

// Gestión de clientes: registrar un cliente y ver los clientes registrados.
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra (finish)
// y se vuelve a la pantalla principal, que sigue en la pila.
class ClientesActivity : ActividadBase() {

    private val viewModel: RegistroViewModel by viewModels { RegistroViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppClientes(viewModel, onVolver = ::finish) }
    }
}
