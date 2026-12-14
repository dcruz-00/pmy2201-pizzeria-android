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
    val totales: Totales,
    val repartidor: String?, // nombre del repartidor asignado, o null
    val entrega: PreferenciaEntrega = PreferenciaEntrega(),  // EFT
    val direccionEntrega: String? = cliente.direccion,       // null = retiro en el local
    val ultimoCambio: Long = 0  // EFT: momento (ms) del último cambio de estado, para las alertas
) {
    val esCombinado: Boolean get() = pedidosOrigen.isNotEmpty()
}

fun Pedido.instantanea(): PedidoRegistrado =
    PedidoRegistrado(
        id, cliente, lineas, fecha, notas, pedidosOrigen, estado, calcularTotal(), repartidor?.nombre,
        entrega, direccionEntrega
    )

// Copia inmutable de un Repartidor, con el pedido que lleva en este momento (si lleva uno).
data class RepartidorRegistrado(
    val nombre: String,
    val telefono: String,
    val vehiculo: String,
    val distanciaKm: Double,
    val disponible: Boolean,
    val pedidoEnCurso: Int?
)

fun Repartidor.instantanea(pedidoEnCurso: Int?): RepartidorRegistrado =
    RepartidorRegistrado(nombre, telefono, vehiculo, distanciaKm, disponible, pedidoEnCurso)
