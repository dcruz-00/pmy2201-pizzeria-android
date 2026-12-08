package cl.duoc.pizzeriaapp.ui.registro

import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.ui.ClienteRepositoryFalso
import cl.duoc.pizzeriaapp.ui.PedidoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ProductoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    // by lazy: el ViewModel se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    // Si se creara al construir la clase, viewModelScope quedaría ligado al Main real (que no
    // existe en la JVM) y el estado nunca se publicaría.

    private val ana = Cliente("Ana Pérez", "+56 (912) 345-678", "ana@mail.cl", "Av. Providencia 123")
    private val luis = Cliente("Luis Soto", "+56 (223) 456-789", "luis@mail.cl", "Los Leones 456")
    private val pepperoni = Pizza("Pepperoni", 8990, mapOf("masa" to 1))

    private val clientes = ClienteRepositoryFalso(listOf(ana, luis))
    private val pedidos = PedidoRepositoryFalso()
    private val viewModel by lazy { RegistroViewModel(clientes, pedidos, ProductoRepositoryFalso(listOf(pepperoni))) }

    // stateIn(WhileSubscribed) solo trabaja si alguien observa: se simula la pantalla.
    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private val estado get() = viewModel.estado.value!!

    private fun llenarFormularioValido() {
        viewModel.cambiarNombre("Marta Díaz")
        viewModel.cambiarTelefono("934567890")
        viewModel.cambiarCorreo("marta@mail.cl")
        viewModel.cambiarDireccion("Irarrázaval 789")
    }

    @Test
    fun muestra_los_clientes_mas_recientes_primero() = runTest {
        observar()
        assertEquals(listOf(luis, ana), estado.clientes)
    }

    @Test
    fun datos_invalidos_muestran_errores_y_no_llaman_al_repositorio() = runTest {
        observar()
        viewModel.cambiarNombre("A1")
        viewModel.registrarCliente()

        assertEquals(4, estado.formularioCliente.errores.size)
        assertTrue(clientes.llamadas.isEmpty())
    }

    @Test
    fun registro_exitoso_limpia_el_formulario_y_avisa() = runTest {
        observar()
        llenarFormularioValido()
        viewModel.registrarCliente()

        assertEquals(FormularioCliente(), estado.formularioCliente)
        assertEquals("Cliente Marta Díaz registrado.", estado.operacion.aviso?.texto)
        assertFalse(estado.operacion.aviso!!.esError)
        assertEquals("Marta Díaz", estado.clientes.first().nombre)
    }

    @Test
    fun cliente_repetido_conserva_el_formulario_y_avisa_error() = runTest {
        observar()
        clientes.respuesta = { ResultadoCliente.YaRegistrado(it) }
        llenarFormularioValido()
        viewModel.registrarCliente()

        assertEquals("Marta Díaz", estado.formularioCliente.nombre)
        assertTrue(estado.operacion.aviso!!.esError)
    }

    @Test
    fun el_progreso_dura_lo_que_tarda_el_repositorio() = runTest {
        observar()
        val respuestaPendiente = CompletableDeferred<Unit>()
        clientes.antesDeResponder = { respuestaPendiente.await() }
        llenarFormularioValido()

        viewModel.registrarCliente()
        assertEquals("Registrando cliente...", estado.operacion.mensajeCarga)
        assertFalse(estado.puedeRegistrarCliente)
        viewModel.registrarCliente() // doble toque: se ignora
        assertEquals(1, clientes.llamadas.size)

        respuestaPendiente.complete(Unit)
        advanceUntilIdle()
        assertNull(estado.operacion.mensajeCarga)
        assertTrue(estado.puedeRegistrarCliente)
    }

    @Test
    fun pedido_usa_el_ultimo_cliente_si_no_se_elige_otro() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.Rechazado("cualquiera")
        viewModel.elegirProducto(pepperoni)
        viewModel.aumentarCantidad()
        viewModel.registrarPedido()

        assertEquals(Triple(luis, pepperoni, 2), pedidos.llamadas.single())
    }

    @Test
    fun pedido_sin_ingredientes_muestra_los_faltantes() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.SinIngredientes(mapOf("pepperoni" to 1))
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        viewModel.registrarPedido()

        assertEquals("No alcanzan los ingredientes. Faltan: pepperoni (1)", estado.operacion.aviso?.texto)
        assertEquals(ana, pedidos.llamadas.single().first)
    }

    @Test
    fun sin_producto_no_se_puede_registrar_y_la_cantidad_queda_entre_1_y_10() = runTest {
        observar()
        assertFalse(estado.puedeRegistrarPedido)

        viewModel.disminuirCantidad()
        assertEquals(1, estado.formularioPedido.cantidad)
        repeat(15) { viewModel.aumentarCantidad() }
        assertEquals(CANTIDAD_MAXIMA_PEDIDO, estado.formularioPedido.cantidad)
        assertFalse(estado.puedeAumentarCantidad)
    }

    @Test
    fun avisoMostrado_borra_el_aviso() = runTest {
        observar()
        llenarFormularioValido()
        viewModel.registrarCliente()
        viewModel.avisoMostrado()
        assertNull(estado.operacion.aviso)
    }
}
