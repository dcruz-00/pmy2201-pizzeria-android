package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import java.time.LocalDate

// Pruebas de integración del ciclo de un pedido (semana 8): avanzar estado con asignación de
// repartidor, cancelar y notas. Usan los repositorios reales sobre la misma fuente de datos.
// Datos de demostración: pedido 1001 (Ana, combinado) y 1003 (Luis), ambos en preparación.
// EFT: repositorios Room sobre una base de datos en memoria (ver ContenedorDePrueba.kt).
class CicloPedidoTest {

    private val datos = nuevoContenedor()

    @After
    fun cerrar() = datos.cerrar()

    private suspend fun avanzar(id: Int) = datos.pedidos.avanzarEstado(id)
    private suspend fun estadoDe(id: Int) = datos.pedidos.pedidos.first().first { it.id == id }.estado

    @Test
    fun avanzar_estado_recorre_el_ciclo_y_asigna_y_libera_al_repartidor_mas_cercano() = runBlocking {
        val listo = avanzar(1003)
        assertTrue(listo is ResultadoCambioEstado.Actualizado)
        assertEquals(EstadoPedido.LISTO, estadoDe(1003))

        val enCamino = avanzar(1003) as ResultadoCambioEstado.Actualizado
        assertEquals(EstadoPedido.EN_CAMINO, enCamino.pedido.estado)
        assertEquals("Pedro", enCamino.pedido.repartidor) // el más cercano (0,8 km)
        assertTrue(enCamino.mensaje.contains("va en camino con Pedro"))

        // La consulta de repartidores ve a Pedro ocupado con el pedido 1003.
        val pedro = datos.repartidores.repartidores.first().first { it.nombre == "Pedro" }
        assertFalse(pedro.disponible)
        assertEquals(1003, pedro.pedidoEnCurso)

        val entregado = avanzar(1003) as ResultadoCambioEstado.Actualizado
        assertEquals(EstadoPedido.ENTREGADO, entregado.pedido.estado)
        val pedroLibre = datos.repartidores.repartidores.first().first { it.nombre == "Pedro" }
        assertTrue(pedroLibre.disponible)
        assertNull(pedroLibre.pedidoEnCurso)

        // Entregado es final: ya no avanza.
        assertTrue(avanzar(1003) is ResultadoCambioEstado.Rechazado)
    }

    @Test
    fun repartidores_se_listan_del_mas_cercano_al_mas_lejano() = runBlocking {
        val nombres = datos.repartidores.repartidores.first().map { it.nombre }
        assertEquals(listOf("Pedro", "Carlos", "Ana"), nombres)
    }

    @Test
    fun cancelar_solo_se_permite_antes_de_salir_a_reparto() = runBlocking {
        val cancelado = datos.pedidos.cancelar(1001)
        assertTrue(cancelado is ResultadoCambioEstado.Actualizado)
        assertEquals(EstadoPedido.CANCELADO, estadoDe(1001))

        // Cancelado es final: no se vuelve a cancelar ni avanza.
        assertTrue(datos.pedidos.cancelar(1001) is ResultadoCambioEstado.Rechazado)
        assertTrue(avanzar(1001) is ResultadoCambioEstado.Rechazado)

        // Un pedido en camino ya no se puede cancelar.
        avanzar(1003)
        avanzar(1003)
        val rechazo = datos.pedidos.cancelar(1003)
        assertTrue(rechazo is ResultadoCambioEstado.Rechazado)
        assertEquals(EstadoPedido.EN_CAMINO, estadoDe(1003))
    }

    @Test
    fun pedido_inexistente_se_rechaza_sin_excepcion() = runBlocking {
        assertTrue(avanzar(9999) is ResultadoCambioEstado.Rechazado)
        assertTrue(datos.pedidos.cancelar(9999) is ResultadoCambioEstado.Rechazado)
    }

    @Test
    fun las_notas_del_pedido_se_guardan() = runBlocking {
        val luis = datos.clientes.clientes.first().last()
        val napolitana = datos.productos.productos.first().first { it.nombre == "Napolitana" }

        val resultado = datos.pedidos.registrar(luis, napolitana, 1, "sin aceitunas") as ResultadoPedido.Registrado

        assertEquals("sin aceitunas", resultado.pedido.notas)
    }
}
