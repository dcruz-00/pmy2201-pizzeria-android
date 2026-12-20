package cl.duoc.pizzeriaapp

import android.app.Notification
import android.app.NotificationManager
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.pizzeriaapp.actividades.PedidosActivity
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import cl.duoc.pizzeriaapp.servicios.SeguimientoPedidoService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Service de la semana 8 con Android real (sugerencia del feedback de la S8): inicia
// SeguimientoPedidoService con un pedido en camino y revisa las notificaciones que el sistema
// muestra de verdad. SeguimientoRepartoTest prueba la misma lógica sin Android; esta prueba
// verifica lo que esa no puede: el paso a primer plano y los avisos en NotificationManager.
// Dura unos 20 s, el tiempo simulado de una entrega.
@RunWith(AndroidJUnit4::class)
class SeguimientoPedidoServiceTest {

    @get:Rule
    val sesion = ReglaSesion() // personal: PedidosActivity exige sesión

    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private val datos = (contexto.applicationContext as PizzeriaApplication).datos
    private val gestor = contexto.getSystemService(NotificationManager::class.java)
    private var pedidoId: Int? = null

    // La prueba registra un pedido real en la base de la app; al terminar lo deja entregado o
    // cancelado y lo elimina, para no dejar rastros en las otras pruebas.
    @After
    fun limpiar() = runBlocking {
        val id = pedidoId ?: return@runBlocking
        when (datos.pedidos.pedidos.first().find { it.id == id }?.estado) {
            null -> return@runBlocking
            EstadoPedido.EN_CAMINO -> datos.pedidos.avanzarEstado(id) // libera al repartidor
            EstadoPedido.ENTREGADO, EstadoPedido.CANCELADO -> Unit
            else -> datos.pedidos.cancelar(id)
        }
        datos.pedidos.eliminar(id)
        gestor.cancel(id)
    }

    @Test
    fun el_servicio_pasa_a_primer_plano_y_avisa_en_camino_por_llegar_y_entregado() {
        val id = runBlocking { pedidoEnCamino() }.also { pedidoId = it }
        gestor.cancel(id)

        // Desde Android 12 un servicio en primer plano solo se inicia con la app visible, igual que
        // en la app real, donde lo inicia PedidosActivity al enviar un pedido a reparto.
        ActivityScenario.launch(PedidosActivity::class.java).use {
            SeguimientoPedidoService.iniciar(contexto, id)

            // Se revisan las notificaciones activas cada 100 ms y se anota cada título nuevo del
            // pedido: los tres avisos usan el mismo ID, así que cada uno reemplaza al anterior.
            val titulos = mutableListOf<String>()
            var vioServicio = false
            val limite = SystemClock.elapsedRealtime() + 40_000
            while (SystemClock.elapsedRealtime() < limite && titulos.lastOrNull()?.endsWith("entregado") != true) {
                for (aviso in gestor.activeNotifications) {
                    if (aviso.id == Notificaciones.ID_SERVICIO) vioServicio = true
                    if (aviso.id == id) {
                        val titulo = aviso.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                        if (titulo != null && titulo != titulos.lastOrNull()) titulos += titulo
                    }
                }
                SystemClock.sleep(100)
            }

            assertTrue("No apareció la notificación fija del servicio en primer plano", vioServicio)
            assertEquals(
                listOf("Pedido N° $id en camino", "Pedido N° $id por llegar", "Pedido N° $id entregado"),
                titulos
            )
            val estado = runBlocking { datos.pedidos.pedidos.first().first { it.id == id }.estado }
            assertEquals(EstadoPedido.ENTREGADO, estado)
        }
    }

    // Registra un pedido de una pizza para el primer cliente y lo avanza hasta En camino (el
    // repositorio le asigna un repartidor). Usa el repositorio, no la pantalla: lo que se prueba
    // aquí es el servicio.
    private suspend fun pedidoEnCamino(): Int {
        val cliente = datos.clientes.clientes.first().first()
        val pizza = datos.productos.productos.first().first { it.nombre == "Napolitana" }
        val registro = datos.pedidos.registrar(cliente, pizza, 1, "prueba del servicio")
        check(registro is ResultadoPedido.Registrado) { "No se pudo registrar el pedido de prueba: $registro" }
        val id = registro.pedido.id
        pedidoId = id
        repeat(2) { // En preparación -> Listo -> En camino
            val cambio = datos.pedidos.avanzarEstado(id)
            check(cambio is ResultadoCambioEstado.Actualizado) { "No se pudo avanzar el pedido de prueba: $cambio" }
        }
        return id
    }
}
