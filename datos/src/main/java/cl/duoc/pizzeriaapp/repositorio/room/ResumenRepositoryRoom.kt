package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.aModelo
import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import cl.duoc.pizzeriaapp.repositorio.ResumenRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

internal class ResumenRepositoryRoom(fuente: FuenteDatosRoom) : ResumenRepository {

    private val bd = fuente.bd

    // Tres consultas pequeñas (COUNT y LIMIT 1) en vez de leer todas las filas, leídas juntas
    // en una transacción cada vez que cambian clientes o pedidos (ver observarTablas).
    // Misma regla que antes: "último cliente" es el último en registrarse, y dos pedidos
    // combinados cuentan como uno (el segundo se eliminó al combinar).
    override val resumen: Flow<ResumenPizzeria> =
        fuente.observarTablas("clientes", "pedidos") {
            ResumenPizzeria(bd.clientes().cantidad(), bd.pedidos().cantidad(), bd.clientes().ultimo()?.aModelo())
        }.distinctUntilChanged()

    override suspend fun actualizar(): ResumenPizzeria = resumen.first()
}
