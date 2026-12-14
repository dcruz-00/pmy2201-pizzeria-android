package cl.duoc.pizzeriaapp.ui.portal

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.PizzaTemporada
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.modelo.Totales
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.repositorio.EventoRepository
import cl.duoc.pizzeriaapp.ui.AutenticacionRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ClienteRepositoryFalso
import cl.duoc.pizzeriaapp.ui.PedidoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ProductoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

// EFT: el portal muestra solo los pedidos del cliente con sesión, su avance y las promociones.
@OptIn(ExperimentalCoroutinesApi::class)
class PortalClienteViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val ana = Cliente("Ana Pérez", "+56 9 1234 5678", "ana@mail.cl", "Av. Providencia 123", "sin cebolla", id = 1)
    private val luis = Cliente("Luis Soto", "+56 2 2345 6789", "luis@mail.cl", "Los Leones 456", id = 2)
    private val sesionAna = UsuarioSesion(10, "Ana Pérez", "ana@mail.cl", Rol.CLIENTE, clienteId = 1)
    private val pizza = Pizza("Pepperoni", 10000, mapOf("masa" to 1))
    private val primavera = PizzaTemporada("Primavera", 10000, mapOf("masa" to 1))

    private fun pedido(id: Int, cliente: Cliente, estado: EstadoPedido, tipo: TipoEntrega = TipoEntrega.DESPACHO) = PedidoRegistrado(
        id, cliente, listOf(LineaPedido(pizza, 1)), LocalDate.of(2026, 12, 15), null, emptyList(), estado,
        Totales(10000, 0, 0, 1900, 11900), if (estado == EstadoPedido.EN_CAMINO) "Pedro" else null, PreferenciaEntrega(tipo)
    )

    private val autenticacion = AutenticacionRepositoryFalso(sesionInicial = sesionAna)
    private val pedidos = PedidoRepositoryFalso().apply {
        this.pedidos.value = listOf(
            pedido(1001, ana, EstadoPedido.ENTREGADO),
            pedido(1002, luis, EstadoPedido.EN_PREPARACION), // de otro cliente: no se ve
            pedido(1003, ana, EstadoPedido.EN_CAMINO)
        )
    }
    private val eventos = MutableStateFlow(
        listOf(
            Evento(3, 3_000, TipoEvento.ALERTA, "Pedido N° 1003 atrasado: lleva 25 min.", 1003, 1, "Sistema"), // interna
            Evento(2, 2_000, TipoEvento.PEDIDO_ESTADO, "Pedido N° 1003: Listo → En camino con Pedro.", 1003, 1, "Administración"),
            Evento(1, 1_000, TipoEvento.PEDIDO_CREADO, "Pedido N° 1002 de Luis Soto: 1 x Pepperoni.", 1002, 2, "Sistema")
        )
    )
    private val repositorioEventos = object : EventoRepository {
        override val eventos = this@PortalClienteViewModelTest.eventos
        override fun dePedido(pedidoId: Int) = eventos.map { lista -> lista.filter { it.pedidoId == pedidoId } }
    }
    private val viewModel by lazy {
        PortalClienteViewModel(
            autenticacion, ClienteRepositoryFalso(listOf(ana, luis)), pedidos,
            ProductoRepositoryFalso(listOf(pizza, primavera)), repositorioEventos, hoy = { LocalDate.of(2026, 12, 15) }
        )
    }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private val estado get() = viewModel.estado.value!!

    @Test
    fun solo_ve_sus_pedidos_separados_en_curso_e_historial() = runTest {
        observar()
        assertEquals(listOf(1003), estado.enCurso.map { it.id })
        assertEquals(listOf(1001), estado.historial.map { it.id })
        assertEquals("2 pedidos · $11.900 en compras", estado.resumen) // solo el entregado cuenta
        assertEquals("sin cebolla", estado.datos?.preferencias)
    }

    @Test
    fun el_avance_depende_de_la_entrega() {
        assertEquals(0.75f, avancePedido(pedido(1, ana, EstadoPedido.EN_CAMINO)), 0.001f)
        assertEquals(2f / 3, avancePedido(pedido(1, ana, EstadoPedido.LISTO, TipoEntrega.RETIRO)), 0.001f)
        assertEquals(0f, avancePedido(pedido(1, ana, EstadoPedido.CANCELADO)), 0.001f)
    }

    @Test
    fun el_seguimiento_muestra_solo_eventos_de_pedidos_y_sin_el_autor() = runTest {
        observar()
        val seguimiento = estado.enCurso.single().seguimiento
        assertEquals(1, seguimiento.size) // la alerta interna no aparece
        assertTrue(seguimiento.single().endsWith("Cambio de estado: Listo → En camino con Pedro."))
        assertTrue(seguimiento.none { it.contains("Administración") })
    }

    @Test
    fun promociones_vigentes_con_precio_con_descuento() = runTest {
        observar()
        assertEquals("Temporada de verano: hasta el 28-02-2027", estado.promocionVigente)
        val promo = estado.promociones.single()
        assertEquals("Primavera", promo.producto)
        assertEquals("$8.000", promo.ahora) // 20 % de descuento
    }

    @Test
    fun al_cerrar_sesion_el_estado_queda_vacio() = runTest {
        observar()
        autenticacion.cerrarSesion()
        assertNull(viewModel.estado.value)
    }
}
