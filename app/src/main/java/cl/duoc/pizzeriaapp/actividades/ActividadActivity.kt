package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.servicios.PlanificadorAlertas
import cl.duoc.pizzeriaapp.ui.AppActividad
import cl.duoc.pizzeriaapp.ui.actividad.ActividadViewModel

// Registro de actividad (EFT): todo lo que pasó en la app (pedidos, clientes, accesos y
// alertas), con filtros. Solo para el personal (rol por defecto de ActividadBase).
class ActividadActivity : ActividadBase() {

    private val viewModel: ActividadViewModel by viewModels { ActividadViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppActividad(viewModel, onVolver = ::volver, onRevisarAlertas = ::revisarAlertas) }
        // Solo al crear la pantalla (no al girarla): si se negó, no se insiste cada vez.
        if (savedInstanceState == null) pedirPermisoNotificaciones("Sin permiso de notificaciones no verás las alertas automáticas.")
    }

    private fun revisarAlertas() {
        PlanificadorAlertas.revisarAhora(this)
        Toast.makeText(this, "Revisando alertas...", Toast.LENGTH_SHORT).show()
    }
}
