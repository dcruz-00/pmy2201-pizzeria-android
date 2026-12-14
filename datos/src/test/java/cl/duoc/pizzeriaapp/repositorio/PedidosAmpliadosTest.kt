package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Tamano
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

// EFT: registrar con varias líneas y preferencia de entrega, y eliminar pedidos (en Room).
class PedidosAmpliadosTest {

    // Reloj fijo a las 18:00: las horas programadas se validan contra esta hora.
    private val ahora = LocalDateTime.of(2026, 12, 15, 18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val datos = nuevoContenedor(reloj = { ahora })

    @After
    fun cerrar() = datos.cerrar()

    private suspend fun producto(nombre: String) = datos.productos.productos.first().first { it.nombre == nombre }
    private suspend fun ana() = datos.clientes.clientes.first().first { it.correo == "ana@mail.cl" }

    @Test
    fun registra_varias_lineas_con_tamano_y_entrega_programada() = runBlocking {
        val lineas = listOf(
            LineaPedido(producto("Pepperoni"), 1, Tamano.FAMILIAR),
            LineaPedido(producto("Bebida cola 1,5 L"), 2)
        )
        val entrega = PreferenciaEntrega(TipoEntrega.DESPACHO, "  Oficina: Huérfanos 1000 ", LocalTime.of(20, 30))
        val resultado = datos.pedidos.registrar(ana(), lineas, entrega, "sin cebolla") as ResultadoPedido.Registrado

        // Se lee de nuevo desde la base de datos: tamaño y entrega quedaron guardados.
        val guardado = datos.pedidos.pedidos.first().first { it.id == resultado.pedido.id }
        assertEquals(Tamano.FAMILIAR, guardado.lineas.first().tamano)
        assertEquals("Oficina: Huérfanos 1000", guardado.direccionEntrega) // sin espacios sobrantes
        assertEquals(LocalTime.of(20, 30), guardado.entrega.horaProgramada)
    }

    @Test
    fun rechaza_hora_sin_anticipacion_y_direccion_demasiado_corta() = runBlocking {
        val lineas = listOf(LineaPedido(producto("Pepperoni"), 1))
        val tarde = datos.pedidos.registrar(ana(), lineas, PreferenciaEntrega(horaProgramada = LocalTime.of(18, 10)))
        assertEquals("Programa la entrega con al menos 30 minutos de anticipación.", (tarde as ResultadoPedido.Rechazado).motivo)

        val corta = datos.pedidos.registrar(ana(), lineas, PreferenciaEntrega(direccion = "ab"))
        assertTrue((corta as ResultadoPedido.Rechazado).motivo.startsWith("Dirección de entrega"))
    }

    @Test
    fun retiro_en_local_no_guarda_direccion_y_no_usa_repartidor() = runBlocking {
        val lineas = listOf(LineaPedido(producto("Napolitana"), 1))
        val entrega = PreferenciaEntrega(TipoEntrega.RETIRO, direccion = "se ignora")
        val id = (datos.pedidos.registrar(ana(), lineas, entrega) as ResultadoPedido.Registrado).pedido.id
        datos.pedidos.avanzarEstado(id)
        val entregado = (datos.pedidos.avanzarEstado(id) as ResultadoCambioEstado.Actualizado).pedido
        assertEquals(EstadoPedido.ENTREGADO, entregado.estado)
        assertNull(entregado.repartidor)
        assertNull(entregado.direccionEntrega)
        assertTrue(datos.repartidores.repartidores.first().all { it.disponible })
    }

    @Test
    fun una_pizza_familiar_descuenta_mas_ingredientes() = runBlocking {
        val antes = datos.productos.inventario.first().stock.getValue("masa")
        datos.pedidos.registrar(ana(), listOf(LineaPedido(producto("Pepperoni"), 1, Tamano.FAMILIAR)), PreferenciaEntrega())
        assertEquals(antes - 2, datos.productos.inventario.first().stock.getValue("masa"))
    }

    @Test
    fun solo_se_eliminan_pedidos_entregados_o_cancelados() = runBlocking {
        val activo = datos.pedidos.pedidos.first().first { !it.estado.esFinal }.id
        assertTrue(datos.pedidos.eliminar(activo) is ResultadoEliminacion.Rechazado)

        datos.pedidos.cancelar(activo)
        assertEquals(ResultadoEliminacion.Eliminado("El pedido N° $activo fue eliminado."), datos.pedidos.eliminar(activo))
        assertTrue(datos.pedidos.pedidos.first().none { it.id == activo })
        assertTrue(datos.pedidos.eliminar(activo) is ResultadoEliminacion.Rechazado) // ya no existe
    }
}
