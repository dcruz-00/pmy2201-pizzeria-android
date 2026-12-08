package cl.duoc.pizzeriaapp.ui

import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel
import cl.duoc.pizzeriaapp.ui.registro.RegistroViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

// Pruebas de integración de las tres capas: ViewModel -> repositorio real -> modelo.
// Se arma la app igual que en PizzeriaApplication (un contenedor compartido), sin latencia
// y con fecha fija, y se verifica que una acción en un ViewModel llegue a los otros dos.
@OptIn(ExperimentalCoroutinesApi::class)
class IntegracionViewModelsTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    // by lazy: el ViewModel se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    // Si se creara al construir la clase, viewModelScope quedaría ligado al Main real (que no
    // existe en la JVM) y el estado nunca se publicaría.

    private val datos = ContenedorDatos(latenciaMs = 0, hoy = { LocalDate.of(2026, 11, 15) })
    private val inicio by lazy { MainViewModel(datos.resumen) }
    private val registro by lazy { RegistroViewModel(datos.clientes, datos.pedidos, datos.productos) }
    private val consulta by lazy { ConsultaViewModel(datos.productos) }

    @Test
    fun la_carga_inicial_llega_a_los_tres_viewmodels() = runTest {
        assertEquals(
            "Hay 2 clientes registrados y 2 pedidos realizados. Último cliente registrado: Luis Soto.",
            inicio.estado.filterNotNull().first().resumen
        )
        val estadoRegistro = registro.estado.filterNotNull().first()
        assertEquals(listOf(1003, 1001), estadoRegistro.pedidos.map { it.id })
        assertTrue(estadoRegistro.pedidos.last().detalle.endsWith("(combinado: N° 1001 + N° 1002)"))
        assertEquals(10, consulta.estado.filterNotNull().first().productos.size)
    }

    @Test
    fun registrar_cliente_y_pedido_actualiza_inicio_y_productos() = runTest {
        val sinPrisa = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(sinPrisa) { inicio.estado.collect {} }
        backgroundScope.launch(sinPrisa) { registro.estado.collect {} }
        backgroundScope.launch(sinPrisa) { consulta.estado.collect {} }
        registro.estado.filterNotNull().first()

        // 1. Cliente nuevo desde RegistroViewModel.
        registro.cambiarNombre("Marta Díaz")
        registro.cambiarTelefono("934567890")
        registro.cambiarCorreo("marta@mail.cl")
        registro.cambiarDireccion("Irarrázaval 789")
        registro.registrarCliente()
        val conCliente = registro.estado.first { it?.operacion?.aviso != null && it.clientes.size == 3 }!!
        assertEquals("Cliente Marta Díaz registrado.", conCliente.operacion.aviso?.texto)
        assertEquals("Marta Díaz", conCliente.formularioPedido.cliente?.nombre) // propuesto para el pedido
        registro.avisoMostrado()

        // 2. Pedido de 2 Napolitanas para ella.
        val napolitana = conCliente.productos.first { it.producto.nombre == "Napolitana" }.producto
        registro.elegirProducto(napolitana)
        registro.aumentarCantidad()
        registro.registrarPedido()
        val conPedido = registro.estado.first { it?.operacion?.aviso != null && it.pedidos.size == 3 }!!
        assertEquals("N° 1004 · Marta Díaz", conPedido.pedidos.first().titulo)

        // 3. MainViewModel y ConsultaViewModel se enteran solos, a través del repositorio.
        assertEquals(
            "Hay 3 clientes registrados y 3 pedidos realizados. Último cliente registrado: Marta Díaz.",
            inicio.estado.first { it?.resumen?.contains("3 pedidos") == true }!!.resumen
        )
        val productos = consulta.estado.first { it?.ultimosMovimientos?.first()?.startsWith("Pedido N° 1004") == true }!!
        assertEquals("1 (stock bajo)", productos.stock.first { it.ingrediente == "tomate" }.cantidad)
        assertEquals("2 (stock bajo)", productos.stock.first { it.ingrediente == "aceitunas" }.cantidad)
    }
}
