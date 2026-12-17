package cl.duoc.pizzeriaapp.servicios

import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.nuevoContenedor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test

// Pruebas de integración del seguimiento de repartos con los repositorios reales.
// Pedido 1003 (Luis Soto) se lleva a "En camino" antes de cada prueba que lo necesita.
class SeguimientoRepartoTest {

    private val datos = nuevoContenedor()

    @After
    fun cerrar() = datos.cerrar()
    private val avisos = mutableListOf<AvisoReparto>()

    private fun seguimiento(tiempoEntregaMs: Long) = SeguimientoReparto(datos.pedidos, tiempoEntregaMs) { avisos.add(it) }
    private suspend fun estadoDe(id: Int) = datos.pedidos.pedidos.first().first { it.id == id }.estado

    private suspend fun enviarAReparto(id: Int) {
        datos.pedidos.avanzarEstado(id) // Listo
        datos.pedidos.avanzarEstado(id) // En camino
    }

    @Test
    fun si_nadie_confirma_avisa_salida_cercania_y_llegada() = runBlocking {
        enviarAReparto(1003)

        seguimiento(tiempoEntregaMs = 50).seguir(1003)

        assertEquals(EstadoPedido.ENTREGADO, estadoDe(1003))
        assertEquals(
            listOf("Pedido N° 1003 en camino", "Pedido N° 1003 por llegar", "Pedido N° 1003 entregado"),
            avisos.map { it.titulo }
        )
        assertEquals("Luis Soto, tu pedido va en camino con Pedro.", avisos.first().texto)
    }

    @Test
    fun si_se_confirma_en_la_app_no_espera_el_tiempo_y_avisa_la_llegada() = runBlocking {
        enviarAReparto(1003)

        val inicio = System.currentTimeMillis()
        val trabajo = launch { seguimiento(tiempoEntregaMs = 10_000).seguir(1003) }
        delay(100)
        datos.pedidos.avanzarEstado(1003) // "Confirmar entrega" en la pantalla de pedidos
        trabajo.join()

        assertTrue(System.currentTimeMillis() - inicio < 5_000)
        assertEquals("Pedido N° 1003 entregado", avisos.last().titulo)
        // Se confirmó antes de la mitad del trayecto: no hubo aviso de "por llegar".
        assertTrue(avisos.none { it.titulo.endsWith("por llegar") })
    }

    @Test
    fun un_pedido_que_no_esta_en_camino_no_se_sigue() = runBlocking {
        seguimiento(tiempoEntregaMs = 50).seguir(1003) // en preparación
        seguimiento(tiempoEntregaMs = 50).seguir(9999) // no existe

        assertTrue(avisos.isEmpty())
        assertEquals(EstadoPedido.EN_PREPARACION, estadoDe(1003))
    }
}
