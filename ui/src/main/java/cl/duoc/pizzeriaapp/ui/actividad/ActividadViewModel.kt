package cl.duoc.pizzeriaapp.ui.actividad

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.CategoriaEvento
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.EventoRepository
import cl.duoc.pizzeriaapp.ui.pedidos.normalizarBusqueda
import cl.duoc.pizzeriaapp.utilidades.formatearMomento
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId

// ===================== Registro de actividad (EFT) =====================

enum class Periodo(val etiqueta: String) { HOY("Hoy"), SEMANA("Últimos 7 días"), TODO("Todo") }

// categoria null = todas.
data class FiltroActividad(
    val categoria: CategoriaEvento? = null,
    val periodo: Periodo = Periodo.TODO,
    val busqueda: String = ""
)

data class FilaEvento(
    val id: Long,
    val momento: String,       // "15-12-2026 14:32"
    val titulo: String,        // "Cambio de estado"
    val descripcion: String,
    val autor: String,         // "por Administración"
    val categoria: CategoriaEvento
)

data class OpcionCategoria(val categoria: CategoriaEvento?, val etiqueta: String) // "Pedidos (12)"

data class EstadoActividad(
    val eventos: List<FilaEvento>,
    val total: Int,
    val filtro: FiltroActividad,
    val categorias: List<OpcionCategoria>
)

// Inicio del período en milisegundos (null = sin límite). "Hoy" empieza a la medianoche local.
fun inicioPeriodo(periodo: Periodo, ahora: Long, zona: ZoneId): Long? {
    val hoy = Instant.ofEpochMilli(ahora).atZone(zona).toLocalDate()
    return when (periodo) {
        Periodo.HOY -> hoy.atStartOfDay(zona).toInstant().toEpochMilli()
        Periodo.SEMANA -> hoy.minusDays(6).atStartOfDay(zona).toInstant().toEpochMilli()
        Periodo.TODO -> null
    }
}

// Filtra por categoría, período y texto (en la descripción, el autor o el tipo; sin tildes).
fun filtrarEventos(eventos: List<Evento>, filtro: FiltroActividad, ahora: Long, zona: ZoneId): List<Evento> {
    val desde = inicioPeriodo(filtro.periodo, ahora, zona)
    val texto = normalizarBusqueda(filtro.busqueda)
    return eventos.filter { evento ->
        (filtro.categoria == null || evento.tipo.categoria == filtro.categoria) &&
                (desde == null || evento.momento >= desde) &&
                (texto.isEmpty() || normalizarBusqueda("${evento.descripcion} ${evento.autor} ${evento.tipo.etiqueta}").contains(texto))
    }
}

fun filaEvento(evento: Evento, zona: ZoneId): FilaEvento = FilaEvento(
    id = evento.id,
    momento = formatearMomento(evento.momento, zona),
    titulo = evento.tipo.etiqueta,
    descripcion = evento.descripcion,
    autor = "por ${evento.autor}",
    categoria = evento.tipo.categoria
)

// ViewModel de ActividadActivity: solo lectura. El reloj y la zona son parámetros para las pruebas.
class ActividadViewModel(
    eventos: EventoRepository,
    private val reloj: () -> Long = { System.currentTimeMillis() },
    private val zona: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private val filtro = MutableStateFlow(FiltroActividad())

    val estado: StateFlow<EstadoActividad?> =
        combine(eventos.eventos, filtro) { lista, actual ->
            val ahora = reloj()
            // El conteo de cada categoría respeta el período y la búsqueda, no la categoría elegida.
            val sinCategoria = filtrarEventos(lista, actual.copy(categoria = null), ahora, zona)
            EstadoActividad(
                eventos = filtrarEventos(lista, actual, ahora, zona).map { filaEvento(it, zona) },
                total = lista.size,
                filtro = actual,
                categorias = listOf(OpcionCategoria(null, "Todas (${sinCategoria.size})")) +
                        CategoriaEvento.entries.map { c ->
                            OpcionCategoria(c, "${c.etiqueta} (${sinCategoria.count { it.tipo.categoria == c }})")
                        }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    fun filtrarCategoria(categoria: CategoriaEvento?) = filtro.update { it.copy(categoria = categoria) }
    fun filtrarPeriodo(periodo: Periodo) = filtro.update { it.copy(periodo = periodo) }
    fun buscar(texto: String) = filtro.update { it.copy(busqueda = texto) }

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { ActividadViewModel(datos.eventos) }
        }
    }
}
