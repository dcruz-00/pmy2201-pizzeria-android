package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import cl.duoc.pizzeriaapp.repositorio.RepartidorRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class RepartidorRepositoryLocal(fuente: FuenteDatosLocal) : RepartidorRepository {

    override val repartidores: Flow<List<RepartidorRegistrado>> =
        fuente.instantanea.map { it.repartidores }.distinctUntilChanged()
}
