package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.alertas.TipoAlerta
import cl.duoc.pizzeriaapp.datos.CUENTA_CLIENTE
import cl.duoc.pizzeriaapp.datos.CUENTA_PERSONAL
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

// EFT: alertas para la sesión actual, sin repetir, y registradas en la actividad.
class AlertasRoomTest {

    // 15-12-2026 a las 18:00 (dentro de la promoción); avanza con avanzarMinutos.
    private var ahora = LocalDateTime.of(2026, 12, 15, 18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val codigos = mutableMapOf<String, String>()
    private val datos = nuevoContenedor(reloj = { ahora }, enviador = { correo, _, codigo, _ -> codigos[correo] = codigo })

    @After
    fun cerrar() = datos.cerrar()

    private fun avanzarMinutos(m: Long) { ahora += m * 60_000 }

    @Test
    fun sin_sesion_no_se_avisa_nada() = runBlocking {
        assertTrue(datos.alertas.revisar().isEmpty())
    }

    @Test
    fun el_personal_recibe_los_atrasos_una_sola_vez_y_quedan_en_la_actividad() = runBlocking {
        datos.autenticacion.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena)
        avanzarMinutos(30) // los pedidos de la demostración llevan 30 minutos en preparación
        val primeras = datos.alertas.revisar()
        assertTrue(primeras.any { it.tipo == TipoAlerta.PEDIDO_ATRASADO && it.pedidoId == 1003 })
        assertTrue(primeras.none { it.tipo == TipoAlerta.PROMOCION }) // es para clientes

        assertTrue(datos.alertas.revisar().isEmpty()) // ya avisadas: no se repiten
        val registradas = datos.eventos.eventos.first().filter { it.tipo == TipoEvento.ALERTA }
        assertEquals(primeras.size, registradas.size)
    }

    @Test
    fun un_cliente_recibe_la_promocion_y_no_las_alertas_del_local() = runBlocking {
        datos.autenticacion.iniciarSesion(CUENTA_CLIENTE.correo, CUENTA_CLIENTE.contrasena)
        avanzarMinutos(30)
        val alertas = datos.alertas.revisar()
        assertEquals(listOf(TipoAlerta.PROMOCION), alertas.map { it.tipo })
        assertTrue(alertas.single().texto.contains("Primavera 20 %"))
    }

    @Test
    fun la_promocion_se_avisa_a_cada_cliente_aunque_compartan_el_telefono() = runBlocking {
        datos.autenticacion.iniciarSesion(CUENTA_CLIENTE.correo, CUENTA_CLIENTE.contrasena)
        assertEquals(1, datos.alertas.revisar().size)
        datos.autenticacion.cerrarSesion()

        // Luis activa su cuenta y entra en el mismo teléfono (misma base de datos).
        datos.autenticacion.solicitarCodigo("luis@mail.cl")
        datos.autenticacion.restablecer("luis@mail.cl", codigos.getValue("luis@mail.cl"), "LuisClave1", "LuisClave1")
        datos.autenticacion.iniciarSesion("luis@mail.cl", "LuisClave1")
        assertEquals(listOf(TipoAlerta.PROMOCION), datos.alertas.revisar().map { it.tipo })
        assertTrue(datos.alertas.revisar().isEmpty()) // y a él tampoco se le repite
    }
}
