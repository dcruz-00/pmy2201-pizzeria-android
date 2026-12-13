package cl.duoc.pizzeriaapp.ui.pedidos

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.Totales
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.ui.ClienteRepositoryFalso
import cl.duoc.pizzeriaapp.ui.PedidoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ProductoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PedidosViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val ana = Cliente("Ana Pérez", "+56 (912) 345-678", "ana@mail.cl", "Av. Providencia 123")
    private val luis = Cliente("Luis Soto", "+56 (223) 456-789", "luis@mail.cl", "Los Leones 456")
    private val pepperoni = Pizza("Pepperoni", 8990, mapOf("masa" to 1))

    private val pedidos = PedidoRepositoryFalso()
    // by lazy: se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    private val viewModel by lazy {
        PedidosViewModel(ClienteRepositoryFalso(listOf(ana, luis)), pedidos, ProductoRepositoryFalso(listOf(pepperoni)))
    }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private val estado get() = viewModel.estado.value!!

    private fun pedido(
        id: Int,
        estado: EstadoPedido,
        repartidor: String? = null,
        notas: String? = null
    ) = PedidoRegistrado(
        id, ana, listOf(LineaPedido(pepperoni, 2)), LocalDate.of(2026, 11, 15), notas,
        pedidosOrigen = emptyList(), estado = estado, totales = Totales(17980, 0, 0, 2871, 17980),
        repartidor = repartidor
    )

    // ===================== Formulario: validación en tiempo real =====================

    @Test
    fun los_errores_aparecen_y_desaparecen_mientras_se_escribe() = runTest {
        observar()
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        assertEquals(ErroresPedido(), estado.errores) // valores iniciales válidos
        assertTrue(estado.puedeRegistrar)

        viewModel.cambiarCantidad("")
        assertEquals("Ingresa la cantidad.", estado.errores.cantidad)
        viewModel.cambiarCantidad("12")
        assertEquals("Entre 1 y 10 unidades.", estado.errores.cantidad)
        viewModel.cambiarNotas("x".repeat(LARGO_MAXIMO_NOTAS + 1))
        assertEquals("Máximo 100 caracteres (tienes 101).", estado.errores.notas)
        assertFalse(estado.puedeRegistrar)

        viewModel.cambiarCantidad("3")
        viewModel.cambiarNotas("sin cebolla")
        assertEquals(ErroresPedido(), estado.errores)
        assertTrue(estado.puedeRegistrar)
    }

    @Test
    fun con_errores_no_se_llama_al_repositorio() = runTest {
        observar()
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        viewModel.cambiarCantidad("abc")
        viewModel.registrar()

        assertTrue(pedidos.llamadas.isEmpty())
    }

    @Test
    fun registra_con_el_cliente_elegido_la_cantidad_escrita_y_las_notas_sin_espacios() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.Registrado(pedido(1004, EstadoPedido.EN_PREPARACION))
        viewModel.elegirCliente(luis)
        viewModel.elegirProducto(pepperoni)
        viewModel.cambiarCantidad(" 2 ")
        viewModel.cambiarNotas("  tocar timbre ")
        viewModel.registrar()

        assertEquals(Triple(luis, pepperoni, 2), pedidos.llamadas.single())
        assertEquals("tocar timbre", pedidos.notasRecibidas.single())
        // Registrado: se limpian cantidad y notas, se mantienen cliente y producto.
        assertEquals(luis, estado.formulario.cliente)
        assertEquals("1", estado.formulario.cantidad)
        assertEquals("", estado.formulario.notas)
        assertEquals(pepperoni, estado.formulario.producto)
    }

    @Test
    fun notas_vacias_se_envian_como_null() = runTest {
        observar()
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        viewModel.cambiarNotas("   ")
        viewModel.registrar()

        assertNull(pedidos.notasRecibidas.single())
    }

    @Test
    fun no_hay_seleccion_por_defecto_y_se_dice_que_falta_elegir() = runTest {
        observar()
        // Hay clientes registrados, pero ninguno queda elegido sin que el usuario lo toque.
        assertNull(estado.formulario.cliente)
        assertFalse(estado.puedeRegistrar)
        assertEquals("Elige un cliente y un producto.", estado.faltaElegir)

        viewModel.elegirProducto(pepperoni)
        assertEquals("Elige un cliente.", estado.faltaElegir)
        viewModel.registrar()
        assertTrue(pedidos.llamadas.isEmpty())

        viewModel.elegirCliente(ana)
        assertNull(estado.faltaElegir)
        assertTrue(estado.puedeRegistrar)
    }

    @Test
    fun pedido_sin_ingredientes_muestra_los_faltantes() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.SinIngredientes(mapOf("pepperoni" to 1))
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        viewModel.registrar()

        assertEquals("No alcanzan los ingredientes. Faltan: pepperoni (1)", estado.operacion.aviso?.texto)
        assertEquals(ana, pedidos.llamadas.single().first)
    }

    // ===================== Lista de pedidos =====================

    @Test
    fun cada_fila_tiene_cliente_estado_y_los_botones_que_corresponden() = runTest {
        observar()
        pedidos.pedidos.value = listOf(
            pedido(1001, EstadoPedido.EN_PREPARACION),
            pedido(1002, EstadoPedido.EN_CAMINO, repartidor = "Pedro"),
            pedido(1003, EstadoPedido.CANCELADO)
        )
        val (cancelado, enCamino, enPreparacion) = estado.pedidos // los más recientes primero

        assertEquals("Ana Pérez", enPreparacion.cliente)
        assertEquals("Pedido N° 1001", enPreparacion.numero)
        assertEquals("En preparación", enPreparacion.estado)
        assertEquals("Marcar listo", enPreparacion.accionAvanzar)
        assertTrue(enPreparacion.puedeCancelar)
        assertEquals("2 x Pepperoni · $17.980", enPreparacion.detalle)

        assertEquals("En camino con Pedro", enCamino.estado)
        assertEquals("Confirmar entrega", enCamino.accionAvanzar)
        assertFalse(enCamino.puedeCancelar)

        assertNull(cancelado.accionAvanzar)
        assertFalse(cancelado.puedeCancelar)
    }

    @Test
    fun avanzar_y_cancelar_llaman_al_repositorio_y_avisan_el_resultado() = runTest {
        observar()
        pedidos.respuestaCambio = ResultadoCambioEstado.Actualizado(
            pedido(1001, EstadoPedido.LISTO), "Notificación para ana@mail.cl: Tu pedido N° 1001 está listo."
        )
        viewModel.avanzarEstado(1001)
        assertEquals("Notificación para ana@mail.cl: Tu pedido N° 1001 está listo.", estado.operacion.aviso?.texto)
        assertFalse(estado.operacion.aviso!!.esError)
        viewModel.avisoMostrado()

        pedidos.respuestaCambio = ResultadoCambioEstado.Rechazado("El pedido N° 1001 no se puede cancelar: está en camino.")
        viewModel.cancelar(1001)
        assertTrue(estado.operacion.aviso!!.esError)

        assertEquals(listOf("avanzar" to 1001, "cancelar" to 1001), pedidos.cambiosPedidos)
    }

    @Test
    fun solo_avisa_la_salida_a_reparto_cuando_el_pedido_queda_en_camino() = runTest {
        observar()
        pedidos.respuestaCambio = ResultadoCambioEstado.Actualizado(pedido(1001, EstadoPedido.LISTO), "listo")
        viewModel.avanzarEstado(1001)
        viewModel.avisoMostrado()
        assertNull(withTimeoutOrNull(100) { viewModel.salidasAReparto.first() })

        pedidos.respuestaCambio = ResultadoCambioEstado.Actualizado(pedido(1001, EstadoPedido.EN_CAMINO, "Pedro"), "en camino")
        viewModel.avanzarEstado(1001)
        assertEquals(1001, viewModel.salidasAReparto.first())
    }

    @Test
    fun enlace_de_confirmacion_destaca_el_pedido_y_avisa_su_estado() = runTest {
        observar()
        pedidos.pedidos.value = listOf(pedido(1002, EstadoPedido.EN_CAMINO, repartidor = "Pedro"))

        viewModel.confirmarDesdeEnlace(1002)
        assertEquals(1002, estado.destacado)
        assertEquals("Pedido N° 1002 de Ana Pérez: En camino con Pedro.", estado.operacion.aviso?.texto)
        viewModel.avisoMostrado()

        viewModel.confirmarDesdeEnlace(9999)
        assertTrue(estado.operacion.aviso!!.esError)
        assertEquals(1002, estado.destacado) // no cambia con un enlace inválido
    }

    @Test
    fun texto_para_compartir_incluye_detalle_total_estado_y_notas() {
        val texto = textoCompartir(pedido(1002, EstadoPedido.EN_CAMINO, repartidor = "Pedro", notas = "sin cebolla"))
        assertEquals(
            """
            Pedido N° 1002 — Pizzería
            Cliente: Ana Pérez
            Dirección: Av. Providencia 123
            • 2 x Pepperoni
            Total: $17.980
            Estado: En camino con Pedro
            Notas: sin cebolla
            """.trimIndent(),
            texto
        )
    }
}
