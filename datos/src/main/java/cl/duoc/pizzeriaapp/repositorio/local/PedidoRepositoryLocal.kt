package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.datos.ResultadoRegistro
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.instantanea
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.utilidades.Resultado
import cl.duoc.pizzeriaapp.utilidades.intentar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class PedidoRepositoryLocal(private val fuente: FuenteDatosLocal) : PedidoRepository {

    override val pedidos: Flow<List<PedidoRegistrado>> =
        fuente.instantanea.map { it.pedidos }.distinctUntilChanged()

    override suspend fun registrar(cliente: Cliente, producto: Producto, cantidad: Int, notas: String?): ResultadoPedido =
        fuente.operar {
            // intentar convierte en Resultado.Fallo los rechazos del modelo (require / check).
            val resultado = intentar {
                require(cliente in fuente.clientes) { "${cliente.nombre} no está registrado como cliente." }
                fuente.pedidos.registrar(cliente, listOf(LineaPedido(producto, cantidad)), fuente.fechaDeHoy(), notas)
            }
            when (resultado) {
                is Resultado.Fallo -> ResultadoPedido.Rechazado(resultado.mensaje)
                is Resultado.Exito -> when (val registro = resultado.valor) {
                    is ResultadoRegistro.Registrado -> ResultadoPedido.Registrado(registro.pedido.instantanea())
                    is ResultadoRegistro.SinIngredientes -> ResultadoPedido.SinIngredientes(registro.faltantes)
                }
            }
        }

    // Despacho decide el estado siguiente y asigna o libera al repartidor. Devuelve solo un
    // mensaje, así que se compara el estado antes y después para saber si el cambio se hizo.
    override suspend fun avanzarEstado(id: Int): ResultadoCambioEstado =
        fuente.operar {
            val pedido = fuente.pedidos.buscar(id)
                ?: return@operar ResultadoCambioEstado.Rechazado("No existe el pedido N° $id.")
            val anterior = pedido.estado
            val mensaje = fuente.despacho.avanzarEstado(pedido)
            if (pedido.estado != anterior) ResultadoCambioEstado.Actualizado(pedido.instantanea(), mensaje)
            else ResultadoCambioEstado.Rechazado(mensaje)
        }

    override suspend fun cancelar(id: Int): ResultadoCambioEstado =
        fuente.operar {
            when (val resultado = intentar { fuente.pedidos.cancelar(id) }) {
                is Resultado.Fallo -> ResultadoCambioEstado.Rechazado(resultado.mensaje)
                is Resultado.Exito -> ResultadoCambioEstado.Actualizado(
                    resultado.valor.instantanea(), "El pedido N° $id fue cancelado."
                )
            }
        }
}
