package cl.duoc.pizzeriaapp.ui.repartidores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.RepartidorRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

// Fila ya preparada para mostrarse: solo textos y el dato que decide el color.
data class FilaRepartidor(
    val nombre: String,
    val detalle: String,     // "moto · a 1,2 km · +56 (911) 112-222"
    val estado: String,      // "Disponible" o "En reparto: pedido N° 1003"
    val disponible: Boolean
)

data class EstadoRepartidores(
    val repartidores: List<FilaRepartidor>, // del más cercano al más lejano
    val disponibles: Int
)

private val formatoChile: Locale = Locale.forLanguageTag("es-CL")

// Función pura (sin ViewModel) para poder probarla directamente.
fun filaRepartidor(repartidor: RepartidorRegistrado): FilaRepartidor {
    val distancia = String.format(formatoChile, "%.1f", repartidor.distanciaKm) // coma decimal
    val estado = when {
        repartidor.disponible -> "Disponible"
        repartidor.pedidoEnCurso != null -> "En reparto: pedido N° ${repartidor.pedidoEnCurso}"
        else -> "Ocupado"
    }
    return FilaRepartidor(
        nombre = repartidor.nombre,
        detalle = "${repartidor.vehiculo} · a $distancia km · ${repartidor.telefono}",
        estado = estado,
        disponible = repartidor.disponible
    )
}

// ViewModel de la pantalla de seguimiento de repartidores (solo consulta). Se actualiza solo
// cuando un pedido sale a reparto o se entrega, porque el repositorio emite una lista nueva.
class RepartidoresViewModel(repositorio: RepartidorRepository) : ViewModel() {

    val estado: StateFlow<EstadoRepartidores?> =
        repositorio.repartidores.map { lista ->
            EstadoRepartidores(lista.map(::filaRepartidor), disponibles = lista.count { it.disponible })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { RepartidoresViewModel(datos.repartidores) }
        }
    }
}
