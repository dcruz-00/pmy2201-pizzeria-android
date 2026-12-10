package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import kotlinx.coroutines.flow.Flow

// Resultado de registrar un pedido. El repositorio convierte en Rechazado las reglas de negocio
// que el modelo expresa con excepciones (cantidad fuera de rango, máximo de pedidos del día),
// así el ViewModel no necesita capturar excepciones.
sealed interface ResultadoPedido {
    data class Registrado(val pedido: PedidoRegistrado) : ResultadoPedido
    data class SinIngredientes(val faltantes: Map<String, Int>) : ResultadoPedido
    data class Rechazado(val motivo: String) : ResultadoPedido
}

// Resultado de avanzar o cancelar un pedido. Actualizado trae el pedido con su estado nuevo
// y el mensaje para el cliente; Rechazado, el motivo por el que el estado no cambió.
sealed interface ResultadoCambioEstado {
    data class Actualizado(val pedido: PedidoRegistrado, val mensaje: String) : ResultadoCambioEstado
    data class Rechazado(val motivo: String) : ResultadoCambioEstado
}

// Contrato de acceso a los pedidos del día.
interface PedidoRepository {
    // Pedidos en orden de registro, como copias inmutables.
    val pedidos: Flow<List<PedidoRegistrado>>

    // Registra un pedido de un producto con la fecha de hoy. Las notas son opcionales.
    suspend fun registrar(cliente: Cliente, producto: Producto, cantidad: Int, notas: String? = null): ResultadoPedido

    // Pasa el pedido al estado siguiente (Listo, En camino con un repartidor, Entregado).
    suspend fun avanzarEstado(id: Int): ResultadoCambioEstado

    // Cancela el pedido si todavía no sale a reparto.
    suspend fun cancelar(id: Int): ResultadoCambioEstado
}
