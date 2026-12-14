package cl.duoc.pizzeriaapp.actividades

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import cl.duoc.pizzeriaapp.servicios.PlanificadorAlertas
import cl.duoc.pizzeriaapp.servicios.RevisionAlertasWorker
import cl.duoc.pizzeriaapp.servicios.mensajeRevision
import cl.duoc.pizzeriaapp.ui.AppActividad
import cl.duoc.pizzeriaapp.ui.actividad.ActividadViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

    // Pide la revisión y, cuando termina, muestra cuántas alertas nuevas hubo (WorkManager
    // informa el estado del trabajo como un Flow).
    private fun revisarAlertas() {
        val id = PlanificadorAlertas.revisarManual(this)
        Toast.makeText(this, "Revisando alertas...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val resultado = WorkManager.getInstance(this@ActividadActivity).getWorkInfoByIdFlow(id)
                .filterNotNull()
                .first { it.state.isFinished }
            val nuevas = if (resultado.state == WorkInfo.State.SUCCEEDED) {
                resultado.outputData.getInt(RevisionAlertasWorker.ALERTAS_NUEVAS, 0)
            } else {
                null
            }
            Toast.makeText(this@ActividadActivity, mensajeRevision(nuevas), Toast.LENGTH_LONG).show()
        }
    }
}
