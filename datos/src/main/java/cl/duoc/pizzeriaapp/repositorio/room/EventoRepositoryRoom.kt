package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.aModelo
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.repositorio.EventoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class EventoRepositoryRoom(private val fuente: FuenteDatosRoom) : EventoRepository {

    private val dao = fuente.bd.eventos()

    override val eventos: Flow<List<Evento>> =
        fuente.observar { dao.observarRecientes() }.map { filas -> filas.map { it.aModelo() } }

    override fun dePedido(pedidoId: Int): Flow<List<Evento>> =
        fuente.observar { dao.observarDePedido(pedidoId) }.map { filas -> filas.map { it.aModelo() } }

    override fun dePedidosDeCliente(clienteId: Long): Flow<List<Evento>> =
        fuente.observar { dao.observarPedidosDeCliente(clienteId) }.map { filas -> filas.map { it.aModelo() } }
}
