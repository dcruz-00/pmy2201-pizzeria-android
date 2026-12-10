package cl.duoc.pizzeriaapp.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.ResumenRepository
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

// Lo que muestra la pantalla de inicio.
data class EstadoInicio(
    val resumen: String, // texto ya armado: "Hay 2 clientes registrados y..."
    val operacion: EstadoOperacion
)

// ViewModel de la pantalla de inicio: resumen y botón "Generar resumen".
// Solo conoce la interfaz ResumenRepository; no sabe de dónde vienen los datos.
class MainViewModel(private val repositorio: ResumenRepository) : ViewModel() {

    private val operaciones = ControlOperaciones(viewModelScope)

    // null mientras se cargan los datos iniciales (la pantalla muestra "Cargando datos...").
    // El resumen se actualiza solo: cuando ClientesViewModel o PedidosViewModel registran algo,
    // el repositorio emite un resumen nuevo y este estado cambia sin que nadie lo pida.
    // WhileSubscribed(5000): si la pantalla deja de observar (por ejemplo, al girar el teléfono),
    // se espera 5 s antes de dejar de escuchar al repositorio.
    val estado: StateFlow<EstadoInicio?> =
        combine(repositorio.resumen, operaciones.estado) { resumen, operacion ->
            EstadoInicio(mensajeResumen(resumen), operacion)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    // Botón "Generar resumen" de la pantalla principal: vuelve a consultar la fuente de datos.
    fun generarResumen() {
        operaciones.ejecutar("Generando resumen...") {
            val resumen = repositorio.actualizar()
            Aviso(
                "Resumen actualizado: ${resumen.totalClientes} clientes y ${resumen.totalPedidos} pedidos.",
                esError = false
            )
        }
    }

    fun avisoMostrado() = operaciones.avisoMostrado()

    companion object {
        // Fábrica: indica cómo crear el ViewModel con su dependencia. ViewModelProvider la usa
        // la primera vez y después entrega la misma instancia (por ejemplo, al girar).
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { MainViewModel(datos.resumen) }
        }
    }
}
