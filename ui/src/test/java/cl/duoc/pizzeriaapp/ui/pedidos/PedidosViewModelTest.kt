package cl.duoc.pizzeriaapp.ui.pedidos

import cl.duoc.pizzeriaapp.modelo.Bebida
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.Tamano
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.modelo.Totales
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoEliminacion
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.ui.ClienteRepositoryFalso
import cl.duoc.pizzeriaapp.ui.PedidoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ProductoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class PedidosViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val ana = Cliente("Ana Pérez", "+56 (912) 345-678", "ana@mail.cl", "Av. Providencia 123")
    private val luis = Cliente("Luis Soto", "+56 (223) 456-789", "luis@mail.cl", "Los Leones 456")
    private val pepperoni = Pizza("Pepperoni", 8990, mapOf("masa" to 1))
    private val bebida = Bebida("Cola 1,5 L", 2000, 1500)

    private val pedidos = PedidoRepositoryFalso()
    // by lazy: se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    private val viewModel by lazy {
        PedidosViewModel(
            ClienteRepositoryFalso(listOf(ana, luis)), pedidos, ProductoRepositoryFalso(listOf(pepperoni, bebida)),
            hoy = { LocalDate.of(2026, 12, 15) }, horaActual = { LocalTime.of(18, 0) }
        )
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
        id, ana, listOf(LineaPedido(pepperoni, 2)), LocalDate.of(2026, 12, 15), notas,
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
        assertEquals("2 x Pepperoni mediana · $17.980", enPreparacion.detalle) // EFT: con tamaño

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
            Entrega: Despacho a Av. Providencia 123 · lo antes posible
            • 2 x Pepperoni mediana
            Total: $17.980
            Estado: En camino con Pedro
            Notas: sin cebolla
            """.trimIndent(),
            texto
        )
    }

    // ===================== EFT: carrito, entrega, filtros y eliminar =====================

    @Test
    fun el_carrito_junta_lineas_iguales_y_registra_todas_con_su_tamano() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.Registrado(pedido(1004, EstadoPedido.EN_PREPARACION))
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        viewModel.elegirTamano(Tamano.FAMILIAR)
        viewModel.agregarLinea()
        viewModel.elegirTamano(Tamano.FAMILIAR)
        viewModel.cambiarCantidad("2")
        viewModel.agregarLinea() // mismo producto y tamaño: se suma a la línea anterior
        viewModel.elegirProducto(bebida)
        viewModel.agregarLinea()

        assertEquals(listOf("3 x Pepperoni familiar", "1 x Cola 1,5 L"), estado.carrito.map { it.descripcion })
        assertFalse(estado.carritoEsSeleccion)
        assertEquals("$50.521", estado.totalEstimado) // (3 x 13.485 + 2.000) x 1,19 = 50.521

        viewModel.quitarLinea(1)
        viewModel.registrar()
        val lineas = pedidos.lineasRecibidas.single()
        assertEquals(1, lineas.size)
        assertEquals(Tamano.FAMILIAR, lineas.single().tamano)
        assertEquals(3, lineas.single().cantidad)
        assertTrue(estado.formulario.lineas.isEmpty()) // registrado: el carrito se vacía
    }

    @Test
    fun el_tamano_solo_aparece_para_pizzas_y_vuelve_a_mediana_al_cambiar_de_producto() = runTest {
        observar()
        viewModel.elegirProducto(pepperoni)
        assertTrue(estado.muestraTamano)
        viewModel.elegirTamano(Tamano.INDIVIDUAL)
        viewModel.elegirProducto(bebida)
        assertFalse(estado.muestraTamano)
        assertEquals(Tamano.MEDIANA, estado.formulario.tamano)
    }

    @Test
    fun entrega_programada_se_valida_y_se_envia() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.Registrado(pedido(1004, EstadoPedido.EN_PREPARACION))
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)

        viewModel.cambiarHora("8:3")
        assertEquals("Formato HH:MM (24 horas), por ejemplo 20:30.", estado.errores.hora)
        viewModel.cambiarHora("18:15") // son las 18:00 en la prueba
        assertEquals("Programa la entrega con al menos 30 minutos de anticipación.", estado.errores.hora)
        assertFalse(estado.puedeRegistrar)
        viewModel.registrar()
        assertTrue(pedidos.llamadas.isEmpty())

        viewModel.cambiarHora("20:30")
        viewModel.cambiarDireccion("  Huérfanos 1000 ")
        viewModel.registrar()
        val entrega = pedidos.entregasRecibidas.single()
        assertEquals(LocalTime.of(20, 30), entrega.horaProgramada)
        assertEquals("Huérfanos 1000", entrega.direccion)
    }

    @Test
    fun retiro_en_local_no_valida_ni_envia_la_direccion_escrita() = runTest {
        observar()
        pedidos.respuesta = ResultadoPedido.Registrado(pedido(1004, EstadoPedido.EN_PREPARACION))
        viewModel.elegirCliente(ana)
        viewModel.elegirProducto(pepperoni)
        viewModel.cambiarDireccion("ab") // demasiado corta para un despacho
        assertEquals("Entre 3 y 100 caracteres.", estado.errores.direccion)
        viewModel.elegirTipoEntrega(TipoEntrega.RETIRO)
        assertNull(estado.errores.direccion)
        viewModel.registrar()
        assertEquals(TipoEntrega.RETIRO, pedidos.entregasRecibidas.single().tipo)
    }

    @Test
    fun filtra_por_estado_busca_sin_tildes_y_ordena() = runTest {
        pedidos.pedidos.value = listOf(
            pedido(1001, EstadoPedido.ENTREGADO),
            pedido(1002, EstadoPedido.EN_CAMINO, repartidor = "Pedro"),
            pedido(1003, EstadoPedido.EN_PREPARACION)
        )
        observar()
        assertEquals(listOf(1003, 1002, 1001), estado.pedidos.map { it.id }) // más recientes primero
        assertEquals("Activos (2)", estado.opcionesFiltro.first { it.filtro == FiltroEstado.ACTIVOS }.etiqueta)

        viewModel.filtrarPorEstado(FiltroEstado.ACTIVOS)
        assertEquals(listOf(1003, 1002), estado.pedidos.map { it.id })
        viewModel.ordenar(OrdenPedidos.ANTIGUOS)
        assertEquals(listOf(1002, 1003), estado.pedidos.map { it.id })

        viewModel.filtrarPorEstado(FiltroEstado.TODOS)
        viewModel.buscar("perez") // "Pérez" sin tilde
        assertEquals(3, estado.pedidos.size)
        viewModel.buscar("N° 1002")
        assertEquals(listOf(1002), estado.pedidos.map { it.id })
        viewModel.buscar("Marta")
        assertTrue(estado.pedidos.isEmpty())
        assertEquals(3, estado.totalPedidos)
    }

    @Test
    fun solo_los_pedidos_terminados_ofrecen_eliminar_y_se_avisa_el_resultado() = runTest {
        pedidos.pedidos.value = listOf(pedido(1001, EstadoPedido.ENTREGADO), pedido(1002, EstadoPedido.LISTO))
        observar()
        assertTrue(estado.pedidos.first { it.id == 1001 }.puedeEliminar)
        assertFalse(estado.pedidos.first { it.id == 1002 }.puedeEliminar)

        pedidos.respuestaEliminar = ResultadoEliminacion.Eliminado("El pedido N° 1001 fue eliminado.")
        viewModel.eliminar(1001)
        assertEquals("eliminar" to 1001, pedidos.cambiosPedidos.single())
        assertEquals("El pedido N° 1001 fue eliminado.", estado.operacion.aviso?.texto)
    }

    @Test
    fun cada_pedido_muestra_su_seguimiento_y_se_despliega() = runTest {
        pedidos.pedidos.value = listOf(pedido(1001, EstadoPedido.LISTO))
        val eventos = MutableStateFlow(
            listOf(
                Evento(2, 2_000, TipoEvento.PEDIDO_ESTADO, "Pedido N° 1001: En preparación → Listo.", 1001, 1, "Administración"),
                Evento(1, 1_000, TipoEvento.PEDIDO_CREADO, "Pedido N° 1001 de Ana Pérez.", 1001, 1, "Sistema"),
                Evento(3, 3_000, TipoEvento.CLIENTE_CREADO, "Cliente Marta registrada.", null, 3, "Administración")
            )
        )
        val conEventos = PedidosViewModel(
            ClienteRepositoryFalso(listOf(ana)), pedidos, ProductoRepositoryFalso(listOf(pepperoni)), eventos = eventos
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { conEventos.estado.collect {} }
        val fila = conEventos.estado.value!!.pedidos.single()
        assertEquals(2, fila.seguimiento.size) // solo los de este pedido
        assertTrue(fila.seguimiento.first().contains("En preparación → Listo. (Administración)"))

        conEventos.alternarSeguimiento(1001)
        assertEquals(setOf(1001), conEventos.estado.value!!.seguimientoAbierto)
    }
}
