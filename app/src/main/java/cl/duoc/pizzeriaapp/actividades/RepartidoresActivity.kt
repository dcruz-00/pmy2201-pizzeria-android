package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppRepartidores
import cl.duoc.pizzeriaapp.ui.repartidores.RepartidoresViewModel

// Seguimiento de repartidores: disponibilidad y pedido en curso de cada uno.
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra y se
// vuelve a la pantalla principal, que sigue en la pila (ver ActividadBase.volver).
class RepartidoresActivity : ActividadBase() {

    private val viewModel: RepartidoresViewModel by viewModels { RepartidoresViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppRepartidores(viewModel, onVolver = ::volver) }
    }
}
