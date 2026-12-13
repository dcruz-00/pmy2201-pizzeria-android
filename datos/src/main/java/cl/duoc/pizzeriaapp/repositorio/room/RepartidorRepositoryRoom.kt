package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.aRegistrado
import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import cl.duoc.pizzeriaapp.repositorio.RepartidorRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class RepartidorRepositoryRoom(fuente: FuenteDatosRoom) : RepartidorRepository {

    // La consulta ya trae el pedido en curso y el orden por distancia (ver RepartidorDao).
    override val repartidores: Flow<List<RepartidorRegistrado>> =
        fuente.observar { fuente.bd.repartidores().observarConPedido() }
            .map { filas -> filas.map { it.aRegistrado() } }
}
