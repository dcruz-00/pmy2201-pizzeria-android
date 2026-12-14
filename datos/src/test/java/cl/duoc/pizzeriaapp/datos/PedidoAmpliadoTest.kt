package cl.duoc.pizzeriaapp.datos

import cl.duoc.pizzeriaapp.inventario.Inventario
import cl.duoc.pizzeriaapp.modelo.Bebida
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.Pedido
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Repartidor
import cl.duoc.pizzeriaapp.modelo.Tamano
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.errorHoraProgramada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

// EFT: tamaño de las pizzas, preferencia de entrega y retiro en el local.
class PedidoAmpliadoTest {

    private val pizza = Pizza("Pepperoni", 10000, mapOf("masa" to 1, "pepperoni" to 3))
    private val bebida = Bebida("Cola", 2000, 1500)
    private val ana = Cliente("Ana Pérez", "+56 9 1234 5678", "ana@mail.cl", "Av. Providencia 123")
    private val fecha = LocalDate.of(2027, 3, 10) // fuera de promoción: totales sin descuento

    @Test
    fun el_tamano_cambia_el_precio_y_el_consumo_de_ingredientes() {
        val familiar = LineaPedido(pizza, 2, Tamano.FAMILIAR)
        assertEquals(15000, familiar.precioUnitario)
        assertEquals(30000, familiar.subtotal)
        assertEquals(mapOf("masa" to 4, "pepperoni" to 10), familiar.ingredientesConsumidos) // ceil(1,5)=2, ceil(4,5)=5

        val individual = LineaPedido(pizza, 1, Tamano.INDIVIDUAL)
        assertEquals(7500, individual.precioUnitario)
        assertEquals(mapOf("masa" to 1, "pepperoni" to 3), individual.ingredientesConsumidos) // ceil(0,75)=1, ceil(2,25)=3
        assertEquals("Pepperoni individual", individual.descripcion)
    }

    @Test
    fun solo_las_pizzas_tienen_tamano() {
        assertThrows(IllegalArgumentException::class.java) { LineaPedido(bebida, 1, Tamano.FAMILIAR) }
        assertEquals("Cola", LineaPedido(bebida, 1).descripcion)
    }

    @Test
    fun el_inventario_descuenta_segun_el_tamano() {
        val inventario = Inventario(mapOf("masa" to 3, "pepperoni" to 20))
        val necesarios = inventario.calcularNecesarios(listOf(LineaPedido(pizza, 2, Tamano.FAMILIAR)))
        assertEquals(mapOf("masa" to 1), inventario.calcularFaltantes(necesarios)) // necesita 4, hay 3
    }

    @Test
    fun combinar_agrupa_por_producto_y_tamano() {
        val a = Pedido(1, ana, listOf(LineaPedido(pizza, 1, Tamano.FAMILIAR)), fecha, null)
        val b = Pedido(2, ana, listOf(LineaPedido(pizza, 1, Tamano.FAMILIAR), LineaPedido(pizza, 1)), fecha, null)
        val combinado = a + b
        assertEquals(2, combinado.lineas.size)
        assertEquals(2, combinado.lineas.first { it.tamano == Tamano.FAMILIAR }.cantidad)
    }

    @Test
    fun retiro_en_el_local_pasa_de_listo_a_entregado_sin_repartidor() {
        val repartidor = Repartidor("Pedro", "+56 9 1111 2222", "Moto", 1.0)
        val pedido = Pedido(1, ana, listOf(LineaPedido(pizza, 1)), fecha, null, entrega = PreferenciaEntrega(TipoEntrega.RETIRO))
        val despacho = Despacho(listOf(repartidor))
        despacho.avanzarEstado(pedido)
        despacho.avanzarEstado(pedido)
        assertEquals(EstadoPedido.ENTREGADO, pedido.estado)
        assertNull(pedido.repartidor)
        assertTrue(repartidor.disponible)
        assertNull(pedido.direccionEntrega)
    }

    @Test
    fun la_direccion_de_entrega_es_la_del_cliente_salvo_que_se_indique_otra() {
        assertEquals("Av. Providencia 123", Pedido(1, ana, listOf(LineaPedido(pizza, 1)), fecha, null).direccionEntrega)
        val otra = PreferenciaEntrega(direccion = "Oficina: Huérfanos 1000")
        assertEquals("Oficina: Huérfanos 1000", Pedido(1, ana, listOf(LineaPedido(pizza, 1)), fecha, null, entrega = otra).direccionEntrega)
    }

    @Test
    fun hora_programada_dentro_del_horario_y_con_anticipacion() {
        val ahora = LocalTime.of(18, 0)
        assertNull(errorHoraProgramada(LocalTime.of(18, 30), ahora))
        assertEquals("Programa la entrega con al menos 30 minutos de anticipación.", errorHoraProgramada(LocalTime.of(18, 29), ahora))
        assertEquals("La hora debe estar entre 12:00 y 23:00.", errorHoraProgramada(LocalTime.of(23, 30), ahora))
        assertEquals("La hora debe estar entre 12:00 y 23:00.", errorHoraProgramada(LocalTime.of(11, 0), LocalTime.of(9, 0)))
        // A las 22:45 ya no se puede programar para hoy.
        assertEquals("Programa la entrega con al menos 30 minutos de anticipación.", errorHoraProgramada(LocalTime.of(23, 0), LocalTime.of(22, 45)))
    }
}
