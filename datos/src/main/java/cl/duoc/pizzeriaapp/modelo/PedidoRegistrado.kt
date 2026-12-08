package cl.duoc.pizzeriaapp.modelo

import java.time.LocalDate

// Copia inmutable de un Pedido. Pedido es mutable (cambia de estado y de repartidor);
// los repositorios entregan esta copia para que las otras capas nunca lean un pedido
// a medio modificar desde otro hilo.
data class PedidoRegistrado(
    val id: Int,
    val cliente: Cliente,
    val lineas: List<LineaPedido>,
    val fecha: LocalDate,
    val notas: String?,
    val pedidosOrigen: List<Int>,
    val estado: EstadoPedido,
    val totales: Totales
) {
    val esCombinado: Boolean get() = pedidosOrigen.isNotEmpty()
}

fun Pedido.instantanea(): PedidoRegistrado =
    PedidoRegistrado(id, cliente, lineas, fecha, notas, pedidosOrigen, estado, calcularTotal())
