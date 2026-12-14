package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppActividad
import cl.duoc.pizzeriaapp.ui.actividad.ActividadViewModel

// Registro de actividad (EFT): todo lo que pasó en la app (pedidos, clientes, accesos y
// alertas), con filtros. Solo para el personal (rol por defecto de ActividadBase).
class ActividadActivity : ActividadBase() {

    private val viewModel: ActividadViewModel by viewModels { ActividadViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppActividad(viewModel, onVolver = ::volver) }
    }
}
