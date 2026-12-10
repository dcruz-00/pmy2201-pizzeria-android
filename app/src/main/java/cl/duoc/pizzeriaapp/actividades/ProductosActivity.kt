package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppProductos
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel

// Catálogo de productos e inventario de ingredientes (solo consulta).
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra y se
// vuelve a la pantalla principal, que sigue en la pila (ver ActividadBase.volver).
class ProductosActivity : ActividadBase() {

    private val viewModel: ConsultaViewModel by viewModels { ConsultaViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppProductos(viewModel, onVolver = ::volver) }
    }
}
