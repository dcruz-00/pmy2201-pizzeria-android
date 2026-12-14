package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.datos.CUENTA_PERSONAL
import cl.duoc.pizzeriaapp.modelo.AUTOR_SISTEMA
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// EFT: registro de actividad (auditoría y seguimiento de cada pedido).
class EventosTest {

    private var ahora = 1_800_000_000_000L
    private val datos = nuevoContenedor(reloj = { ahora++ }) // cada evento en un momento distinto

    @After
    fun cerrar() = datos.cerrar()

    @Test
    fun la_demostracion_deja_el_evento_de_creacion_de_cada_pedido() = runBlocking {
        val creados = datos.eventos.eventos.first().filter { it.tipo == TipoEvento.PEDIDO_CREADO }
        assertEquals(2, creados.size) // 1001 (combinado) y 1003
        assertTrue(creados.all { it.autor == AUTOR_SISTEMA })
        assertTrue(creados.any { it.descripcion.contains("combinación de N° 1001 + N° 1002") })
    }

    @Test
    fun cada_cambio_de_estado_queda_en_el_seguimiento_del_pedido_con_su_autor() = runBlocking {
        datos.autenticacion.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena)
        datos.pedidos.avanzarEstado(1003)
        datos.pedidos.avanzarEstado(1003)

        val seguimiento = datos.eventos.dePedido(1003).first()
        assertEquals(
            listOf("Pedido N° 1003: Listo → En camino con Pedro.", "Pedido N° 1003: En preparación → Listo."),
            seguimiento.take(2).map { it.descripcion }
        )
        assertTrue(seguimiento.take(2).all { it.autor == CUENTA_PERSONAL.nombre })
        assertEquals(TipoEvento.PEDIDO_CREADO, seguimiento.last().tipo) // el más antiguo, al final
    }

    @Test
    fun el_historial_se_conserva_aunque_se_elimine_el_pedido() = runBlocking {
        datos.pedidos.cancelar(1003)
        datos.pedidos.eliminar(1003)
        val tipos = datos.eventos.dePedido(1003).first().map { it.tipo }
        assertEquals(listOf(TipoEvento.PEDIDO_ELIMINADO, TipoEvento.PEDIDO_CANCELADO, TipoEvento.PEDIDO_CREADO), tipos)
    }

    @Test
    fun el_acceso_queda_auditado_incluidos_los_intentos_fallidos() = runBlocking {
        datos.autenticacion.iniciarSesion(CUENTA_PERSONAL.correo, "Incorrecta1")
        datos.autenticacion.iniciarSesion("nadie@mail.cl", "Incorrecta1")
        datos.autenticacion.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena)
        datos.autenticacion.cerrarSesion()

        val acceso = datos.eventos.eventos.first().filter { it.tipo.categoria.name == "ACCESO" }.map { it.tipo }
        assertEquals(
            listOf(TipoEvento.SESION_CERRADA, TipoEvento.SESION_INICIADA, TipoEvento.SESION_FALLIDA, TipoEvento.SESION_FALLIDA),
            acceso
        )
    }

    @Test
    fun editar_un_cliente_registra_que_campos_cambiaron() = runBlocking {
        val luis = datos.clientes.clientes.first().first { it.correo == "luis@mail.cl" }
        datos.clientes.actualizar(luis.id, luis.nombre, luis.telefono, luis.correo, "Av. Italia 900", "sin cebolla")
        val evento = datos.eventos.eventos.first().first { it.tipo == TipoEvento.CLIENTE_EDITADO }
        assertEquals("Cliente Luis Soto: cambió dirección, preferencias.", evento.descripcion)
        assertEquals(luis.id, evento.clienteId)
    }

    @Test
    fun una_operacion_rechazada_no_deja_evento() = runBlocking {
        val antes = datos.eventos.eventos.first().size
        datos.pedidos.eliminar(1003) // en preparación: se rechaza
        assertEquals(antes, datos.eventos.eventos.first().size)
    }
}
