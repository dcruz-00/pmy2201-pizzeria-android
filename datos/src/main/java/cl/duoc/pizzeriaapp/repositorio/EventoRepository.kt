package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.Evento
import kotlinx.coroutines.flow.Flow

// EFT: lectura del registro de actividad. Los eventos los escriben los otros repositorios en la
// misma transacción que la acción que registran (si la acción falla, no queda evento).
interface EventoRepository {
    // Últimos 500 eventos, del más reciente al más antiguo.
    val eventos: Flow<List<Evento>>

    // Historial de un pedido (seguimiento), del más reciente al más antiguo.
    fun dePedido(pedidoId: Int): Flow<List<Evento>>

    // Eventos de los pedidos de un cliente (portal del cliente).
    fun dePedidosDeCliente(clienteId: Long): Flow<List<Evento>>
}
