package cl.duoc.pizzeriaapp.ui.clientes

import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.ui.ClienteRepositoryFalso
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

// Pruebas del formulario de clientes (venían de RegistroViewModelTest, semana 7).
@OptIn(ExperimentalCoroutinesApi::class)
class ClientesViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val ana = Cliente("Ana Pérez", "+56 (912) 345-678", "ana@mail.cl", "Av. Providencia 123")
    private val luis = Cliente("Luis Soto", "+56 (223) 456-789", "luis@mail.cl", "Los Leones 456")

    private val clientes = ClienteRepositoryFalso(listOf(ana, luis))
    // by lazy: se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    private val viewModel by lazy { ClientesViewModel(clientes) }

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
        assertEquals(listOf(luis, ana), estado.clientes.map { it.cliente })
    }

    @Test
    fun datos_invalidos_muestran_errores_y_no_llaman_al_repositorio() = runTest {
        observar()
        viewModel.cambiarNombre("A1")
        viewModel.registrar()

        assertEquals(4, estado.formulario.errores.size)
        assertTrue(clientes.llamadas.isEmpty())
    }

    @Test
    fun registro_exitoso_limpia_el_formulario_y_avisa() = runTest {
        observar()
        llenarFormularioValido()
        viewModel.registrar()

        assertEquals(FormularioCliente(), estado.formulario)
        assertEquals("Cliente Marta Díaz registrado.", estado.operacion.aviso?.texto)
        assertFalse(estado.operacion.aviso!!.esError)
        assertEquals("Marta Díaz", estado.clientes.first().nombre)
    }

    @Test
    fun cliente_repetido_conserva_el_formulario_y_avisa_error() = runTest {
        observar()
        clientes.respuesta = { ResultadoCliente.YaRegistrado(it) }
        llenarFormularioValido()
        viewModel.registrar()

        assertEquals("Marta Díaz", estado.formulario.nombre)
        assertTrue(estado.operacion.aviso!!.esError)
    }

    @Test
    fun el_progreso_dura_lo_que_tarda_el_repositorio() = runTest {
        observar()
        val respuestaPendiente = CompletableDeferred<Unit>()
        clientes.antesDeResponder = { respuestaPendiente.await() }
        llenarFormularioValido()

        viewModel.registrar()
        assertEquals("Registrando cliente...", estado.operacion.mensajeCarga)
        assertFalse(estado.puedeRegistrar)
        viewModel.registrar() // doble toque: se ignora
        assertEquals(1, clientes.llamadas.size)

        respuestaPendiente.complete(Unit)
        advanceUntilIdle()
        assertNull(estado.operacion.mensajeCarga)
        assertTrue(estado.puedeRegistrar)
    }

    @Test
    fun avisoMostrado_borra_el_aviso() = runTest {
        observar()
        llenarFormularioValido()
        viewModel.registrar()
        viewModel.avisoMostrado()
        assertNull(estado.operacion.aviso)
    }
}
