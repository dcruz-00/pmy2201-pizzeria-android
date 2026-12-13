package cl.duoc.pizzeriaapp.ui

import cl.duoc.pizzeriaapp.ui.clientes.ClientesViewModel
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel
import cl.duoc.pizzeriaapp.ui.pedidos.EstadoPedidos
import cl.duoc.pizzeriaapp.ui.pedidos.PedidosViewModel
import cl.duoc.pizzeriaapp.ui.repartidores.RepartidoresViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.After
import org.junit.Test

// Pruebas de integración de las tres capas: ViewModel -> repositorio real -> modelo.
// Se arma la app igual que en PizzeriaApplication (un contenedor compartido), con Room en
// memoria y fecha fija, y se verifica que una acción en un ViewModel llegue a los demás.
// Semana 8: cada Activity tiene su ViewModel; aunque estén en pantallas distintas, comparten
// los repositorios, así que lo que se hace en una se ve en las otras.
@OptIn(ExperimentalCoroutinesApi::class)
class IntegracionViewModelsTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    // by lazy: el ViewModel se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    // Si se creara al construir la clase, viewModelScope quedaría ligado al Main real (que no
    // existe en la JVM) y el estado nunca se publicaría.

    private val datos = nuevoContenedor()
    private val creados = mutableListOf<ViewModel>()
    private fun <T : ViewModel> creado(viewModel: T): T = viewModel.also { creados.add(it) }

    private val inicio by lazy { creado(MainViewModel(datos.resumen)) }
    private val clientes by lazy { creado(ClientesViewModel(datos.clientes)) }
    private val pedidos by lazy { creado(PedidosViewModel(datos.clientes, datos.pedidos, datos.productos)) }
    private val consulta by lazy { creado(ConsultaViewModel(datos.productos)) }
    private val repartidores by lazy { creado(RepartidoresViewModel(datos.repartidores)) }

    // EFT: con Room, los datos llegan desde hilos de la base de datos. Al terminar se cancelan
    // los ViewModels (como hace Android al cerrar la pantalla) y se ESPERA a que terminen antes
    // de cerrar la base y de que la regla quite Dispatchers.Main; si no, una corrutina que
    // termina tarde intenta volver a un Main que ya no existe y falla la prueba siguiente.
    @After
    fun cerrar() = runBlocking {
        creados.forEach { it.viewModelScope.cancel() }
        creados.forEach { it.viewModelScope.coroutineContext.job.join() }
        datos.cerrar()
    }

    @Test
    fun la_carga_inicial_llega_a_todos_los_viewmodels() = runTest {
        assertEquals(
            "Hay 2 clientes registrados y 2 pedidos realizados. Último cliente registrado: Luis Soto.",
            inicio.estado.filterNotNull().first().resumen
        )
        assertEquals(2, clientes.estado.filterNotNull().first().clientes.size)
        val estadoPedidos = pedidos.estado.filterNotNull().first()
        assertEquals(listOf(1003, 1001), estadoPedidos.pedidos.map { it.id })
        assertTrue(estadoPedidos.pedidos.last().detalle.contains("(combinado: N° 1001 + N° 1002)"))
        assertEquals(10, consulta.estado.filterNotNull().first().productos.size)
        assertEquals(3, repartidores.estado.filterNotNull().first().disponibles)
    }

    @Test
    fun registrar_cliente_y_pedido_actualiza_inicio_y_productos() = runTest {
        val sinPrisa = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(sinPrisa) { inicio.estado.collect {} }
        backgroundScope.launch(sinPrisa) { clientes.estado.collect {} }
        backgroundScope.launch(sinPrisa) { pedidos.estado.collect {} }
        backgroundScope.launch(sinPrisa) { consulta.estado.collect {} }
        clientes.estado.filterNotNull().first()

        // 1. Cliente nuevo desde ClientesViewModel (ClientesActivity).
        clientes.cambiarNombre("Marta Díaz")
        clientes.cambiarTelefono("934567890")
        clientes.cambiarCorreo("marta@mail.cl")
        clientes.cambiarDireccion("Irarrázaval 789")
        clientes.registrar()
        val conCliente = clientes.estado.first { it?.operacion?.aviso != null && it.clientes.size == 3 }!!
        assertEquals("Cliente Marta Díaz registrado.", conCliente.operacion.aviso?.texto)

        // PedidosViewModel (otra Activity) ya la tiene para elegir, primera de la lista,
        // sin que nadie se lo diga.
        val formulario = pedidos.estado.first { it?.clientes?.size == 3 }!!
        val marta = formulario.clientes.first()
        assertEquals("Marta Díaz", marta.nombre)

        // 2. Pedido de 2 Napolitanas para ella, con la cantidad escrita en el campo de texto.
        val napolitana = formulario.productos.first { it.producto.nombre == "Napolitana" }.producto
        pedidos.elegirCliente(marta)
        pedidos.elegirProducto(napolitana)
        pedidos.cambiarCantidad("2")
        pedidos.registrar()
        val conPedido = pedidos.estado.first { it?.operacion?.aviso != null && it.pedidos.size == 3 }!!
        assertEquals("Pedido N° 1004", conPedido.pedidos.first().numero)
        assertEquals("Marta Díaz", conPedido.pedidos.first().cliente)

        // 3. MainViewModel y ConsultaViewModel se enteran solos, a través del repositorio.
        assertEquals(
            "Hay 3 clientes registrados y 3 pedidos realizados. Último cliente registrado: Marta Díaz.",
            inicio.estado.first { it?.resumen?.contains("3 pedidos") == true }!!.resumen
        )
        val productos = consulta.estado.first { it?.ultimosMovimientos?.first()?.startsWith("Pedido N° 1004") == true }!!
        assertEquals("1 (stock bajo)", productos.stock.first { it.ingrediente == "tomate" }.cantidad)
        assertEquals("2 (stock bajo)", productos.stock.first { it.ingrediente == "aceitunas" }.cantidad)
    }

    @Test
    fun enviar_un_pedido_a_reparto_ocupa_al_repartidor_y_entregarlo_lo_libera() = runTest {
        val sinPrisa = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(sinPrisa) { pedidos.estado.collect {} }
        backgroundScope.launch(sinPrisa) { repartidores.estado.collect {} }
        pedidos.estado.filterNotNull().first()

        // Pedido 1003 (Luis): En preparación -> Listo -> En camino. Cada paso espera a que la
        // operación termine (aviso publicado): mientras sigue en curso, otro toque se ignora.
        pedidos.avanzarEstado(1003)
        terminado(1003, "Listo")
        pedidos.avanzarEstado(1003)
        val enCamino = terminado(1003, "En camino con Pedro")
        assertTrue(enCamino.operacion.aviso!!.texto.contains("va en camino con Pedro"))
        assertEquals("Confirmar entrega", fila(enCamino, 1003)?.accionAvanzar)

        // RepartidoresViewModel (otra Activity) ve a Pedro ocupado con ese pedido.
        val ocupado = repartidores.estado.first { it?.disponibles == 2 }!!
        assertEquals("En reparto: pedido N° 1003", ocupado.repartidores.first { it.nombre == "Pedro" }.estado)

        // Entregado: Pedro vuelve a estar disponible.
        pedidos.avanzarEstado(1003)
        terminado(1003, "Entregado")
        assertEquals(3, repartidores.estado.first { it?.disponibles == 3 }!!.disponibles)
    }

    // Espera a que el pedido llegue al estado y a que la operación publique su aviso; luego
    // marca el aviso como mostrado, como hace la pantalla después del Snackbar.
    private suspend fun terminado(id: Int, estado: String): EstadoPedidos {
        val actual = pedidos.estado.first { fila(it, id)?.estado == estado && it?.operacion?.aviso != null }!!
        pedidos.avisoMostrado()
        return actual
    }

    private fun fila(estado: EstadoPedidos?, id: Int) =
        estado?.pedidos?.firstOrNull { it.id == id }
}
