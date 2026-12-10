package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppPedidos
import cl.duoc.pizzeriaapp.ui.registro.RegistroViewModel

// Gestión de pedidos: registrar un pedido y ver los pedidos del día.
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra (finish)
// y se vuelve a la pantalla principal, que sigue en la pila.
class PedidosActivity : ActividadBase() {

    private val viewModel: RegistroViewModel by viewModels { RegistroViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppPedidos(viewModel, onVolver = ::finish) }
    }
}
