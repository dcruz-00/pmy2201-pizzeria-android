package cl.duoc.pizzeriaapp.servicios

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Totales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

// EFT: cuándo se programa el aviso de una entrega programada (30 minutos antes).
class PlanificadorAlertasTest {

    private val zona = ZoneOffset.UTC
    private val hoy = LocalDate.of(2026, 12, 15)
    private val ahora = hoy.atTime(18, 0).toInstant(zona).toEpochMilli()
    private val cliente = Cliente("Ana Pérez", "+56 9 1234 5678", "ana@mail.cl", "Av. Providencia 123")

    private fun pedido(hora: LocalTime?, estado: EstadoPedido = EstadoPedido.EN_PREPARACION, fecha: LocalDate = hoy) =
        PedidoRegistrado(
            1004, cliente, listOf(LineaPedido(Pizza("Pepperoni", 10000, mapOf("masa" to 1)), 1)), fecha, null,
            emptyList(), estado, Totales(10000, 0, 0, 1900, 11900), null, PreferenciaEntrega(horaProgramada = hora)
        )

    @Test
    fun el_aviso_queda_30_minutos_antes_de_la_hora() {
        assertEquals(90 * 60_000L, retrasoAvisoProgramado(pedido(LocalTime.of(20, 0)), ahora, zona)) // 19:30 - 18:00
    }

    @Test
    fun sin_hora_terminado_de_otro_dia_o_ya_pasado_no_se_programa() {
        assertNull(retrasoAvisoProgramado(pedido(null), ahora, zona))
        assertNull(retrasoAvisoProgramado(pedido(LocalTime.of(20, 0), EstadoPedido.ENTREGADO), ahora, zona))
        assertNull(retrasoAvisoProgramado(pedido(LocalTime.of(20, 0), fecha = hoy.minusDays(1)), ahora, zona))
        assertNull(retrasoAvisoProgramado(pedido(LocalTime.of(18, 20)), ahora, zona)) // el aviso tocaba a las 17:50
    }
}
