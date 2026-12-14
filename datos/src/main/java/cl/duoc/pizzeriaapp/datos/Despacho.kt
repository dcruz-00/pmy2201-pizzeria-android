package cl.duoc.pizzeriaapp.datos

import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Pedido
import cl.duoc.pizzeriaapp.modelo.Repartidor
import cl.duoc.pizzeriaapp.modelo.TipoEntrega

// Responsabilidad única: el ciclo de entrega de un pedido (lógica de las semanas 1 a 3).
// Desde la semana 8 lo usan la pantalla de pedidos y el servicio de seguimiento.
class Despacho(val repartidores: List<Repartidor>) {

    // Repartidor disponible más cercano: se ordena por distancia y find toma el primero libre.
    fun asignarRepartidor(): Repartidor? =
        repartidores.sortedBy { it.distanciaKm }.find { it.disponible }

    // Avanza el pedido al estado siguiente y devuelve un mensaje para el usuario.
    fun avanzarEstado(pedido: Pedido): String {
        val id = pedido.id
        return when (pedido.estado) {
            EstadoPedido.EN_PREPARACION -> {
                pedido.cambiarEstado(EstadoPedido.LISTO)
                pedido.cliente.notificar("Tu pedido N° $id está listo.")
            }
            EstadoPedido.LISTO -> {
                // EFT: si el cliente retira en el local, no se asigna repartidor.
                if (pedido.entrega.tipo == TipoEntrega.RETIRO) {
                    pedido.cambiarEstado(EstadoPedido.ENTREGADO)
                    return pedido.cliente.notificar("Tu pedido N° $id fue retirado en el local. ¡Buen provecho!")
                }
                val repartidor = asignarRepartidor()
                    ?: return "No hay repartidores disponibles. El pedido N° $id sigue en estado Listo."
                repartidor.entregarPedido(pedido)
                pedido.cliente.notificar("Tu pedido N° $id va en camino con ${repartidor.nombre}.")
            }
            EstadoPedido.EN_CAMINO -> {
                val repartidor = pedido.repartidor
                if (repartidor != null && repartidor.confirmarEntrega(pedido)) {
                    pedido.cliente.notificar("Tu pedido N° $id fue entregado. ¡Buen provecho!")
                } else {
                    "No se pudo confirmar la entrega del pedido N° $id."
                }
            }
            EstadoPedido.ENTREGADO -> "El pedido N° $id ya fue entregado."
            EstadoPedido.CANCELADO -> "El pedido N° $id está cancelado."
        }
    }
}
