package cl.duoc.pizzeriaapp.ui.clientes

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.Totales
import cl.duoc.pizzeriaapp.repositorio.ResultadoEliminacion
import cl.duoc.pizzeriaapp.ui.ClienteRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

// EFT: editar, eliminar, buscar, ordenar y resumen de compras de los clientes.
@OptIn(ExperimentalCoroutinesApi::class)
class ClientesCrudTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val ana = Cliente("Ana Pérez", "+56 9 1234 5678", "ana@mail.cl", "Av. Providencia 123", "sin cebolla", id = 1)
    private val luis = Cliente("Luis Soto", "+56 2 2345 6789", "luis@mail.cl", "Los Leones 456", id = 2)
    private val pizza = Pizza("Pepperoni", 10000, mapOf("masa" to 1))

    private fun pedido(id: Int, cliente: Cliente, estado: EstadoPedido, total: Int) = PedidoRegistrado(
        id, cliente, listOf(LineaPedido(pizza, 1)), LocalDate.of(2026, 12, 15), null,
        pedidosOrigen = emptyList(), estado = estado, totales = Totales(total, 0, 0, 0, total), repartidor = null
    )

    private val clientes = ClienteRepositoryFalso(listOf(ana, luis))
    private val pedidos = MutableStateFlow(
        listOf(
            pedido(1001, ana, EstadoPedido.ENTREGADO, 20000),
            pedido(1002, ana, EstadoPedido.CANCELADO, 99000), // cancelado: no cuenta como gasto
            pedido(1003, luis, EstadoPedido.EN_PREPARACION, 15000)
        )
    )
    private val viewModel by lazy { ClientesViewModel(clientes, pedidos) }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private val estado get() = viewModel.estado.value!!
    private fun fila(id: Long) = estado.clientes.first { it.id == id }

    @Test
    fun cada_tarjeta_resume_las_compras_y_el_historial() = runTest {
        observar()
        assertEquals("2 pedidos · $20.000 en compras", fila(1).resumen)
        assertEquals("1 pedido · 1 en curso · $0 en compras", fila(2).resumen)
        assertEquals("sin cebolla", fila(1).preferencias)
        assertNull(fila(2).preferencias)
        assertTrue(fila(1).historial.first().startsWith("N° 1002 · 15-12-2026 · Cancelado"))
    }

    @Test
    fun solo_se_ofrece_eliminar_a_clientes_sin_pedidos_en_curso() = runTest {
        observar()
        assertTrue(fila(1).puedeEliminar)
        assertNull(fila(1).motivoNoEliminar)
        assertFalse(fila(2).puedeEliminar)
        assertEquals("No se puede eliminar: tiene 1 pedido en curso.", fila(2).motivoNoEliminar)

        clientes.respuestaEliminar = ResultadoEliminacion.Eliminado("Cliente Ana Pérez eliminado junto con 2 pedidos de su historial.")
        viewModel.eliminar(1)
        assertEquals("eliminar:1", clientes.cambios.single())
        assertEquals(listOf(2L), estado.clientes.map { it.id })
        assertEquals("Cliente Ana Pérez eliminado junto con 2 pedidos de su historial.", estado.operacion.aviso?.texto)
    }

    @Test
    fun editar_carga_el_formulario_y_guardar_actualiza_en_vez_de_registrar() = runTest {
        observar()
        viewModel.editarCliente(ana)
        assertTrue(estado.formulario.editando)
        assertEquals("sin cebolla", estado.formulario.preferencias)

        viewModel.cambiarDireccion("Av. Italia 900")
        viewModel.registrar()
        assertEquals("actualizar:1", clientes.cambios.single())
        assertEquals("Av. Italia 900", fila(1).direccion)
        assertFalse(estado.formulario.editando) // guardado: el formulario vuelve a "nuevo"
        assertEquals("Datos de Ana Pérez actualizados.", estado.operacion.aviso?.texto)
    }

    @Test
    fun cancelar_edicion_limpia_el_formulario_sin_guardar() = runTest {
        observar()
        viewModel.editarCliente(luis)
        viewModel.cancelarEdicion()
        assertFalse(estado.formulario.editando)
        assertEquals("", estado.formulario.nombre)
        assertTrue(clientes.cambios.isEmpty())
    }

    @Test
    fun preferencias_demasiado_largas_no_se_envian() = runTest {
        observar()
        viewModel.editarCliente(luis)
        viewModel.cambiarPreferencias("x".repeat(151))
        viewModel.registrar()
        assertEquals(listOf("Preferencias: máximo 150 caracteres."), estado.formulario.errores)
        assertTrue(clientes.cambios.isEmpty())
    }

    @Test
    fun busca_sin_tildes_por_nombre_correo_o_telefono_y_ordena() = runTest {
        observar()
        viewModel.buscar("perez")
        assertEquals(listOf("Ana Pérez"), estado.clientes.map { it.nombre })
        viewModel.buscar("LUIS@")
        assertEquals(listOf("Luis Soto"), estado.clientes.map { it.nombre })
        viewModel.buscar("2 2345") // teléfono de Luis, con espacios
        assertEquals(listOf("Luis Soto"), estado.clientes.map { it.nombre })
        viewModel.buscar("")

        viewModel.ordenar(OrdenClientes.MAYOR_GASTO)
        assertEquals(listOf("Ana Pérez", "Luis Soto"), estado.clientes.map { it.nombre })
        viewModel.ordenar(OrdenClientes.RECIENTES)
        assertEquals(listOf("Luis Soto", "Ana Pérez"), estado.clientes.map { it.nombre })
    }

    @Test
    fun el_historial_se_abre_y_se_cierra() = runTest {
        observar()
        viewModel.alternarHistorial(1)
        assertEquals(setOf(1L), estado.expandidos)
        viewModel.alternarHistorial(1)
        assertTrue(estado.expandidos.isEmpty())
    }
}
