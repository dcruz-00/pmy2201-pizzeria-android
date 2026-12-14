package cl.duoc.pizzeriaapp.ui.actividad

import cl.duoc.pizzeriaapp.modelo.CategoriaEvento
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.repositorio.EventoRepository
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

// EFT: registro de actividad con filtros por categoría, período y texto.
@OptIn(ExperimentalCoroutinesApi::class)
class ActividadViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val zona = ZoneOffset.UTC
    private fun en(dia: Int, hora: Int) = LocalDateTime.of(2026, 12, dia, hora, 0).toInstant(zona).toEpochMilli()
    private val ahora = en(15, 18)

    private val eventos = MutableStateFlow(
        listOf(
            Evento(4, en(15, 17), TipoEvento.PEDIDO_ESTADO, "Pedido N° 1003: Listo → En camino con Pedro.", 1003, 2, "Administración"),
            Evento(3, en(15, 9), TipoEvento.SESION_INICIADA, "Administración inició sesión (personal).", null, null, "Administración"),
            Evento(2, en(12, 12), TipoEvento.CLIENTE_CREADO, "Cliente Marta Díaz registrado.", null, 3, "Administración"),
            Evento(1, en(1, 12), TipoEvento.PEDIDO_CREADO, "Pedido N° 1001 de Ana Pérez.", 1001, 1, "Sistema")
        )
    )
    private val repositorio = object : EventoRepository {
        override val eventos: Flow<List<Evento>> = this@ActividadViewModelTest.eventos
        override fun dePedido(pedidoId: Int) = eventos.map { lista -> lista.filter { it.pedidoId == pedidoId } }
        override fun dePedidosDeCliente(clienteId: Long) = eventos.map { lista -> lista.filter { it.clienteId == clienteId } }
    }
    private val viewModel by lazy { ActividadViewModel(repositorio, reloj = { ahora }, zona = zona) }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private val estado get() = viewModel.estado.value!!

    @Test
    fun muestra_todo_con_fecha_hora_y_autor() = runTest {
        observar()
        assertEquals(4, estado.eventos.size)
        val primero = estado.eventos.first()
        assertEquals("15-12-2026 17:00", primero.momento)
        assertEquals("Cambio de estado", primero.titulo)
        assertEquals("por Administración", primero.autor)
    }

    @Test
    fun filtra_por_categoria_con_conteos() = runTest {
        observar()
        assertEquals("Pedidos (2)", estado.categorias.first { it.categoria == CategoriaEvento.PEDIDOS }.etiqueta)
        viewModel.filtrarCategoria(CategoriaEvento.PEDIDOS)
        assertEquals(listOf(4L, 1L), estado.eventos.map { it.id })
        viewModel.filtrarCategoria(null)
        assertEquals(4, estado.eventos.size)
    }

    @Test
    fun filtra_por_periodo_desde_la_medianoche() = runTest {
        observar()
        viewModel.filtrarPeriodo(Periodo.HOY)
        assertEquals(listOf(4L, 3L), estado.eventos.map { it.id })
        viewModel.filtrarPeriodo(Periodo.SEMANA) // desde el 9 de diciembre
        assertEquals(listOf(4L, 3L, 2L), estado.eventos.map { it.id })
        assertEquals("Todas (3)", estado.categorias.first().etiqueta) // los conteos respetan el período
    }

    @Test
    fun busca_sin_tildes_en_descripcion_y_autor() = runTest {
        observar()
        viewModel.buscar("1003")
        assertEquals(listOf(4L), estado.eventos.map { it.id })
        viewModel.buscar("marta diaz")
        assertEquals(listOf(2L), estado.eventos.map { it.id })
        viewModel.buscar("sistema")
        assertEquals(listOf(1L), estado.eventos.map { it.id })
    }
}
