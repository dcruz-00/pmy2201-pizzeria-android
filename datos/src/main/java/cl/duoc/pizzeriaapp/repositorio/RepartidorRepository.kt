package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import kotlinx.coroutines.flow.Flow

// Contrato de consulta de los repartidores (pantalla de seguimiento). Solo lectura: los
// repartidores se asignan y se liberan al avanzar el estado de un pedido (PedidoRepository).
interface RepartidorRepository {
    // Del más cercano al más lejano. Emite una lista nueva cada vez que cambian.
    val repartidores: Flow<List<RepartidorRegistrado>>
}
