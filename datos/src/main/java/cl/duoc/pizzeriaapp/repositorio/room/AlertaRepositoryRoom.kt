package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.alertas.Alerta
import cl.duoc.pizzeriaapp.alertas.evaluarAlertas
import cl.duoc.pizzeriaapp.bd.AlertaEnviadaEntity
import cl.duoc.pizzeriaapp.modelo.AUTOR_SISTEMA
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.promociones.descripcionPromocion
import cl.duoc.pizzeriaapp.repositorio.AlertaRepository
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import kotlinx.coroutines.flow.first

internal class AlertaRepositoryRoom(
    private val fuente: FuenteDatosRoom,
    private val pedidos: PedidoRepository
) : AlertaRepository {

    private val bd = fuente.bd

    override suspend fun revisar(): List<Alerta> {
        // Se leen antes de la transacción: armar los pedidos (catálogo, totales) es trabajo de CPU.
        val listaPedidos = pedidos.pedidos.first()
        val promocion = descripcionPromocion(fuente.catalogo.todos())

        return fuente.transaccion {
            val ahora = fuente.ahora()
            val usuario = bd.usuarios().sesion()?.takeIf { it.sesion.venceEn > ahora }?.usuario
                ?: return@transaccion emptyList()
            val stock = bd.inventario().stock().associate { it.ingrediente to it.cantidad }

            val paraEsteUsuario = evaluarAlertas(listaPedidos, stock, promocion, ahora)
                .filter { alerta ->
                    alerta.destinatario == usuario.rol &&
                            (usuario.rol == Rol.PERSONAL || alerta.clienteId == null || alerta.clienteId == usuario.clienteId)
                }
                // Las de clientes se marcan por cliente: si otro cliente usa el teléfono, también las recibe.
                .map { if (usuario.rol == Rol.CLIENTE) it.copy(clave = "${it.clave}-c${usuario.clienteId}") else it }

            if (paraEsteUsuario.isEmpty()) return@transaccion emptyList()
            val enviadas = bd.alertas().yaEnviadas(paraEsteUsuario.map { it.clave }).toSet()
            val nuevas = paraEsteUsuario.filter { it.clave !in enviadas }
            for (alerta in nuevas) {
                bd.alertas().marcar(AlertaEnviadaEntity(alerta.clave, ahora))
                fuente.registrarEvento(
                    TipoEvento.ALERTA, "${alerta.titulo}: ${alerta.texto} (para ${usuario.nombre})",
                    pedidoId = alerta.pedidoId, clienteId = alerta.clienteId, autor = AUTOR_SISTEMA
                )
            }
            nuevas
        }
    }
}
