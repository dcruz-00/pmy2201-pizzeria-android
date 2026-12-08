package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import cl.duoc.pizzeriaapp.repositorio.ResumenRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class ResumenRepositoryLocal(private val fuente: FuenteDatosLocal) : ResumenRepository {

    override val resumen: Flow<ResumenPizzeria> =
        fuente.instantanea.map { it.resumen }.distinctUntilChanged()

    override suspend fun actualizar(): ResumenPizzeria =
        fuente.operar { ResumenPizzeria.desde(fuente.clientes, fuente.pedidos) }
}
