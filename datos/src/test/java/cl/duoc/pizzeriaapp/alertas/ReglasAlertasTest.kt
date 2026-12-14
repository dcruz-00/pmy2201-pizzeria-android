package cl.duoc.pizzeriaapp.alertas

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.Totales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

// EFT: reglas de las notificaciones automáticas (funciones puras, sin Android).
class ReglasAlertasTest {

    private val zona = ZoneOffset.UTC
    private val hoy = LocalDate.of(2026, 12, 15)
    private val ahora = LocalDateTime.of(hoy, LocalTime.of(20, 0)).toInstant(zona).toEpochMilli()
    private fun haceMinutos(m: Long) = ahora - m * 60_000

    private val ana = Cliente("Ana Pérez", "+56 9 1234 5678", "ana@mail.cl", "Av. Providencia 123", id = 1)
    private val pizza = Pizza("Pepperoni", 10000, mapOf("masa" to 1))

    private fun pedido(id: Int, estado: EstadoPedido, desde: Long, entrega: PreferenciaEntrega = PreferenciaEntrega()) =
        PedidoRegistrado(
            id, ana, listOf(LineaPedido(pizza, 1)), hoy, null, emptyList(), estado,
            Totales(10000, 0, 0, 1900, 11900), null, entrega, ana.direccion, ultimoCambio = desde
        )

    private fun evaluar(vararg pedidos: PedidoRegistrado, stock: Map<String, Int> = emptyMap(), promo: String = "") =
        evaluarAlertas(pedidos.toList(), stock, promo, ahora, zona)

    @Test
    fun pedido_en_preparacion_mas_de_20_minutos_avisa_al_personal() {
        assertTrue(evaluar(pedido(1, EstadoPedido.EN_PREPARACION, haceMinutos(20))).isEmpty()) // justo 20: todavía no
        val alerta = evaluar(pedido(1, EstadoPedido.EN_PREPARACION, haceMinutos(25))).single()
        assertEquals(TipoAlerta.PEDIDO_ATRASADO, alerta.tipo)
        assertEquals(Rol.PERSONAL, alerta.destinatario)
        assertEquals("Lleva 25 minutos en preparación (Ana Pérez).", alerta.texto)
    }

    @Test
    fun listo_sin_salir_avisa_al_personal_y_si_es_retiro_tambien_al_cliente() {
        val despacho = evaluar(pedido(2, EstadoPedido.LISTO, haceMinutos(16)))
        assertEquals(listOf(TipoAlerta.LISTO_SIN_SALIR), despacho.map { it.tipo })
        assertTrue(despacho.single().texto.endsWith("no sale a reparto."))

        val retiro = evaluar(pedido(3, EstadoPedido.LISTO, haceMinutos(1), PreferenciaEntrega(TipoEntrega.RETIRO)))
        val paraCliente = retiro.single()
        assertEquals(TipoAlerta.LISTO_PARA_RETIRO, paraCliente.tipo)
        assertEquals(Rol.CLIENTE, paraCliente.destinatario)
        assertEquals(1L, paraCliente.clienteId)
    }

    @Test
    fun entrega_programada_avisa_30_minutos_antes_si_todavia_no_sale() {
        fun programado(hora: LocalTime, estado: EstadoPedido = EstadoPedido.EN_PREPARACION) =
            pedido(4, estado, haceMinutos(1), PreferenciaEntrega(horaProgramada = hora))
        assertTrue(evaluar(programado(LocalTime.of(20, 31))).isEmpty())  // falta más de media hora
        assertEquals("Debe entregarse a las 20:30 (en 30 min) y está en preparación.", evaluar(programado(LocalTime.of(20, 30))).single().texto)
        assertTrue(evaluar(programado(LocalTime.of(20, 10), EstadoPedido.EN_CAMINO)).isEmpty()) // ya salió
        assertTrue(evaluar(programado(LocalTime.of(19, 50))).isEmpty()) // ya pasó la hora: lo cubre "atrasado"
    }

    @Test
    fun stock_bajo_o_agotado_y_la_clave_cambia_si_sigue_bajando() {
        val alertas = evaluar(stock = mapOf("masa" to 10, "tomate" to 3, "queso" to 0))
        assertEquals(listOf("Stock bajo (3): tomate", "Stock agotado: queso"), alertas.map { it.titulo })
        val masTarde = evaluar(stock = mapOf("tomate" to 2)).single()
        assertTrue(masTarde.clave != alertas.first().clave) // 3 -> 2: aviso nuevo
    }

    @Test
    fun promocion_vigente_para_clientes_una_vez_al_dia() {
        val promo = evaluar(promo = "Primavera 20 %").single()
        assertEquals(TipoAlerta.PROMOCION, promo.tipo)
        assertEquals("promo-2026-12-15", promo.clave)
        assertEquals("Descuentos hasta el 28-02-2027: Primavera 20 %.", promo.texto)
    }

    @Test
    fun pedidos_terminados_no_generan_alertas() {
        assertTrue(evaluar(pedido(5, EstadoPedido.ENTREGADO, haceMinutos(120)), pedido(6, EstadoPedido.CANCELADO, haceMinutos(120))).isEmpty())
    }
}
