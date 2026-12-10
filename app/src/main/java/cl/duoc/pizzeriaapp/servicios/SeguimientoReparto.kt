package cl.duoc.pizzeriaapp.servicios

import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// Mensaje para el cliente sobre su pedido. El servicio lo muestra como notificación.
data class AvisoReparto(val pedidoId: Int, val titulo: String, val texto: String)

// Lógica del seguimiento de un reparto, separada del Service de Android: no usa Context ni
// notificaciones, solo el repositorio y una función para avisar. Así se prueba con JUnit,
// y SeguimientoPedidoService queda como una capa delgada.
class SeguimientoReparto(
    private val pedidos: PedidoRepository,
    private val tiempoEntregaMs: Long,
    private val avisar: (AvisoReparto) -> Unit
) {

    // Sigue un pedido en camino hasta que termina:
    // 1. Avisa al cliente que su pedido va en camino.
    // 2. Espera la entrega: si alguien la confirma en la app antes de tiempoEntregaMs, la toma;
    //    si no, la simula al cumplirse el tiempo (el repartidor "llega").
    // 3. Si quedó entregado, avisa al cliente que llegó.
    suspend fun seguir(id: Int) {
        val pedido = buscar(id) ?: return
        if (pedido.estado != EstadoPedido.EN_CAMINO) return
        avisar(
            AvisoReparto(
                id, "Pedido N° $id en camino",
                "${pedido.cliente.nombre}, tu pedido va en camino con ${pedido.repartidor ?: "nuestro repartidor"}."
            )
        )

        // null = se cumplió el tiempo sin que el estado cambiara en la app.
        val cambioEnLaApp = withTimeoutOrNull(tiempoEntregaMs) {
            pedidos.pedidos.first { lista -> lista.find { it.id == id }?.estado != EstadoPedido.EN_CAMINO }
        }
        if (cambioEnLaApp == null) pedidos.avanzarEstado(id)

        val final = buscar(id)
        if (final?.estado == EstadoPedido.ENTREGADO) {
            avisar(AvisoReparto(id, "Pedido N° $id entregado", "${final.cliente.nombre}, tu pedido llegó. ¡Buen provecho!"))
        }
    }

    private suspend fun buscar(id: Int) = pedidos.pedidos.first().find { it.id == id }
}
